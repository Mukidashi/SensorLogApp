package com.example.sensorlog.camera2

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.hardware.camera2.*
import android.hardware.camera2.CameraCaptureSession.CaptureCallback
import android.media.*
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.util.Range
import android.util.SparseIntArray
import android.view.Surface
import com.example.android.camera.utils.FileUtils
import com.example.android.camera.utils.YUVUtil
import com.example.sensorlog.VideoRecordAndCheckActivity
import com.example.sensorlog.di.IoDispatcher
import com.example.sensorlog.repository.EncodeDecodeDataRepo
import com.example.sensorlog.util.ScreenOrientationHelper
import dagger.hilt.android.qualifiers.ActivityContext
import kotlinx.coroutines.*
import java.io.File
import java.io.IOException
import java.util.*
import javax.inject.Inject


class CameraCapture @Inject constructor(
    @ActivityContext val context: Context, var encodeDecodeDataRepo: EncodeDecodeDataRepo,
    private val externalScope: CoroutineScope,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    private val TAG = CameraCapture::class.simpleName

    interface CapFirstFrameListener {
        fun onSensorTimeStampAvailable(timeStamp: Long)
    }

    private var pictureCaptureListener: PictureCaptureListener? = null;

    interface PictureCaptureListener {
        fun onPictureCaptureFinish(filePath: String)
    }

    companion object {
        const val videoHeight = 1080
        const val videoWidth = 1920
        const val camFps: Int = 30
//        const val bitRate: Int = 30_000_000
        const val bitRate: Int = 20_000_000
        private var useOIS: Boolean = true
//        private var focusDist: Float = 0.0f
//        private var focusDist: Float = 0.1429f  // equals to 7m
        private var focusDist: Float = 1.0f
        private var camExpTime: Long = 4000000 // 1/250 shutter speed
    }


    private val cameraManager: CameraManager =
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private lateinit var cameraId: String
    private lateinit var backgroundHandlerThread: HandlerThread
    private lateinit var backgroundHandler: Handler
    private lateinit var cameraCharacteristics: CameraCharacteristics
    private lateinit var cameraDevice: CameraDevice
    private lateinit var cameraCaptureSession: CameraCaptureSession
    private lateinit var captureDataReader: ImageReader // for take photo
    private lateinit var startRecordId: String // record folder id
    private lateinit var captureJpegName: String // capture file name
    private lateinit var previewSurface: Surface // for UI preview
    private lateinit var previewRequestBuilder: CaptureRequest.Builder
    private lateinit var recordRequestBuilder: CaptureRequest.Builder
    private lateinit var currentRequestBuilder: CaptureRequest.Builder
    private lateinit var mediaRecorder: MediaRecorder

    /* zoom parameter */
    private val maxZOOM = 100 // zoom max value
    private var mStepWidth = 0.0f // zoom width step value
    private var mStepHeight = 0.0f // zoom height step value

    private var bCapFirstFrame: Boolean = false

    private var orientations: SparseIntArray = SparseIntArray(4).apply {
        append(Surface.ROTATION_0, 90)
        append(Surface.ROTATION_90, 0)
        append(Surface.ROTATION_180, 270)
        append(Surface.ROTATION_270, 180)
    }

    private fun startBackgroundThread() {
        backgroundHandlerThread = HandlerThread("CameraVideoThread")
        backgroundHandlerThread.start()
        backgroundHandler = Handler(backgroundHandlerThread.looper)
    }

    private fun stopBackgroundThread() {
        backgroundHandlerThread.quitSafely()
        backgroundHandlerThread.join()
    }

    //close camera
    fun closeCamera() {
        externalScope.launch(ioDispatcher) {
            cameraDevice.close()
            cameraCaptureSession.close()
            captureDataReader.close()
            stopBackgroundThread()
        }
    }

    fun closeCameraSync() {
        cameraDevice.close()
        cameraCaptureSession.close()
        captureDataReader.close()
        stopBackgroundThread()
    }

    private fun initZoomParameter() {
        val rect =
            cameraCharacteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        // The maximum ratio between both active area width and crop region width
        val maxDigitalZoom =
            cameraCharacteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)

        // minWidth and minHeight for crop_rect
        val minWidth = rect!!.width() / maxDigitalZoom!!
        val minHeight = rect.height() / maxDigitalZoom
        mStepWidth = (rect.width() - minWidth) / maxZOOM / 2
        mStepHeight = (rect.height() - minHeight) / maxZOOM / 2
    }

    private fun initPreviewRequestAndStart() {
        previewRequestBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
        // preview surface
        previewRequestBuilder.addTarget(previewSurface) // for surface view
        // In this mode, the AF algorithm modifies the lens position continually to attempt
        // to provide a constantly-in-focus image stream
        previewRequestBuilder.set(
            CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
        )
        // The camera device's auto-white balance routine is active
        previewRequestBuilder.set(
            CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO
        )

        currentRequestBuilder = previewRequestBuilder

        cameraCaptureSession.setRepeatingRequest(
            previewRequestBuilder.build(), null, backgroundHandler
        )
    }

    fun startPreview() {
        cameraDevice.createCaptureSession(
            listOf(previewSurface, captureDataReader.surface),
            object : CameraCaptureSession.StateCallback() {
                override fun onConfigureFailed(session: CameraCaptureSession) {
                    Log.e(TAG, "capture session onConfigureFailed!!")
                }

                override fun onConfigured(session: CameraCaptureSession) {
                    cameraCaptureSession = session
                    initZoomParameter()
                    initPreviewRequestAndStart()
                }
            },
            backgroundHandler
        )
    }

    fun handleZoom(zoom: Int) {
        var mZoom = zoom
        if (mZoom > maxZOOM) mZoom = maxZOOM
        if (mZoom <= 0) mZoom = 1

        val rect: Rect? =
            cameraCharacteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
        val cropW = (mStepWidth * mZoom).toInt()
        val cropH = (mStepHeight * mZoom).toInt()
        val zoomRect =
            Rect(rect!!.left + cropW, rect.top + cropH, rect.right - cropW, rect.bottom - cropH)

        currentRequestBuilder.set(CaptureRequest.SCALER_CROP_REGION, zoomRect)
        cameraCaptureSession.stopRepeating()
        cameraCaptureSession.capture(currentRequestBuilder.build(), object : CaptureCallback() {
            override fun onCaptureCompleted(
                session: CameraCaptureSession,
                request: CaptureRequest,
                result: TotalCaptureResult
            ) {
                cameraCaptureSession.setRepeatingRequest(
                    currentRequestBuilder.build(), null, backgroundHandler
                )
            }
        }, null)
    }

    fun setupCamera(
        previewSurface: Surface,
    ) {
        startBackgroundThread()
        this.previewSurface = previewSurface
        val cameraIds: Array<String> = cameraManager.cameraIdList

        for (id in cameraIds) {
            if (cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING)
                == CameraCharacteristics.LENS_FACING_FRONT
            ) {
                continue
            }

            captureDataReader = ImageReader.newInstance(
                videoWidth, videoHeight, ImageFormat.JPEG, 1
            ).apply {
                setOnImageAvailableListener({ reader ->
                    pictureCaptureListener?.onPictureCaptureFinish(
                        FileUtils.saveJpeg(
                            context,
                            startRecordId,
                            captureJpegName,
                            reader.acquireNextImage()
                        )
                    )
                }, backgroundHandler)
            }

            cameraId = id
        }

        cameraCharacteristics = cameraManager.getCameraCharacteristics(cameraId)
    }

    /**
     * Camera State Callbacks
     */
    private val cameraStateCallback = object : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            cameraDevice = camera
            startPreview()
        }

        override fun onDisconnected(cameraDevice: CameraDevice) {
            //
        }

        override fun onError(cameraDevice: CameraDevice, error: Int) {
            val errorMsg = when (error) {
                ERROR_CAMERA_DEVICE -> "Fatal (device)"
                ERROR_CAMERA_DISABLED -> "Device policy"
                ERROR_CAMERA_IN_USE -> "Camera in use"
                ERROR_CAMERA_SERVICE -> "Fatal (service)"
                ERROR_MAX_CAMERAS_IN_USE -> "Maximum cameras in use"
                else -> "Unknown"
            }
            Log.e(TAG, "Error when trying to connect camera $errorMsg")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectCamera() {
        cameraManager.openCamera(cameraId, cameraStateCallback, backgroundHandler)
    }

    private fun setupMediaRecorder(fileId: String, fileName: String) {
        val file =
            File(FileUtils.getMediaFileDir(context, fileId), fileName)
        mediaRecorder = MediaRecorder().apply {
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(file.path)
            setVideoEncodingBitRate(bitRate)
            setVideoFrameRate(camFps)
            setVideoSize(videoWidth, videoHeight)
            setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            for (pl in MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).codecInfo.getCapabilitiesForType(
                MediaFormat.MIMETYPE_VIDEO_AVC
            ).profileLevels) {
                if (pl.profile == MediaCodecInfo.CodecProfileLevel.AVCProfileMain) {
                    setVideoEncodingProfileLevel(pl.profile, pl.level)
                } else if (pl.profile == MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline) {
                    setVideoEncodingProfileLevel(pl.profile, pl.level)
                }
            }
            //setOrientationHint(90) // portrait video set Orientation to 90
            if (VideoRecordAndCheckActivity.screenOrientation == ScreenOrientationHelper.ORIENTATION_TYPE_270) {
                setOrientationHint(0)
            } else if (VideoRecordAndCheckActivity.screenOrientation == ScreenOrientationHelper.ORIENTATION_TYPE_90) {
                setOrientationHint(180)
            }
            try {
                prepare()
            } catch (e: IOException) {
                e.printStackTrace();
            }
        }
    }

    fun startRecord(
        fileId: String,
        fileName: String,
        capFirstFrameListener: CapFirstFrameListener,
        picCaptureListener: PictureCaptureListener
    ) {
        externalScope.launch(ioDispatcher) {
            startRecordId = fileId
            pictureCaptureListener = picCaptureListener
            setupMediaRecorder(startRecordId, fileName)
            takePhoto(startRecordId + "_start.jpeg")

            recordRequestBuilder = cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_RECORD)
            recordRequestBuilder.addTarget(mediaRecorder.surface) // for encoder
            recordRequestBuilder.addTarget(previewSurface) // for surface view

            // Sets user requested FPS for all targets
            recordRequestBuilder.set(
                CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                Range(camFps, camFps)
            )

            val calibrated =
                cameraCharacteristics.get(CameraCharacteristics.LENS_INFO_FOCUS_DISTANCE_CALIBRATION)
            Log.d(TAG, "FD calibrated:$calibrated")

            if (focusDist >= 0.0f) {
                recordRequestBuilder.set(
                    CaptureRequest.CONTROL_AF_MODE,
                    0
                ) //0:Off 1:Auto 2:Macro 3:Continuous Video 4:CONTINUOUS_PICTURE
                // CaptureRequest.LENS_FOCUS_DISTANCE: A value of 0.0f means infinity focus.
                recordRequestBuilder.set(CaptureRequest.LENS_FOCUS_DISTANCE, focusDist)
            } else {
                recordRequestBuilder.set(CaptureRequest.CONTROL_AF_MODE, 1)
            }

//            recordRequestBuilder.set(CaptureRequest.CONTROL_AE_MODE,0)
//            recordRequestBuilder.set(CaptureRequest.CONTROL_AE_EXPOSURE_COMPENSATION,0)
//            recordRequestBuilder.set(CaptureRequest.SENSOR_EXPOSURE_TIME, camExpTime)

            if (useOIS) {
                recordRequestBuilder.set(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                )
            } else {
                recordRequestBuilder.set(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF
                )
            }

            // The camera device's auto-white balance routine is active
            recordRequestBuilder.set(
                CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO
            )

            currentRequestBuilder = recordRequestBuilder

            cameraCaptureSession.stopRepeating()

            bCapFirstFrame = false
            cameraDevice.createCaptureSession(
                listOf(previewSurface, mediaRecorder.surface, captureDataReader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Log.e(TAG, "capture session onConfigureFailed!!")
                    }

                    override fun onConfigured(session: CameraCaptureSession) {
                        cameraCaptureSession = session
                        cameraCaptureSession.capture(
                            recordRequestBuilder.build(),
                            object : CaptureCallback() {
                                override fun onCaptureCompleted(
                                    session: CameraCaptureSession,
                                    request: CaptureRequest,
                                    result: TotalCaptureResult
                                ) {
                                    cameraCaptureSession.setRepeatingRequest(
                                        recordRequestBuilder.build(), object : CaptureCallback() {
                                            override fun onCaptureCompleted(
                                                session: CameraCaptureSession,
                                                request: CaptureRequest,
                                                result: TotalCaptureResult
                                            ) {
                                                if (!bCapFirstFrame) {
                                                    bCapFirstFrame = true
                                                    val firstTimeStamp =
                                                        result.get(CaptureResult.SENSOR_TIMESTAMP)!!
                                                    capFirstFrameListener.onSensorTimeStampAvailable(
                                                        firstTimeStamp
                                                    )
                                                }
                                            }
                                        }, backgroundHandler
                                    )
                                    mediaRecorder.start()
                                }
                            },
                            backgroundHandler
                        )
                    }
                },
                backgroundHandler
            )
        }
    }

    private fun takePhoto(photoName: String) {
        this.captureJpegName = photoName
        cameraCaptureSession.capture(
            cameraDevice.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                set(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
                addTarget(captureDataReader.surface)
            }.build(), null, null
        )
    }

    fun stopRecord(picCaptureListener: PictureCaptureListener) {
        externalScope.launch(ioDispatcher) {
            pictureCaptureListener = picCaptureListener
            takePhoto(startRecordId + "_end.jpeg")
            mediaRecorder.stop()
            mediaRecorder.reset()
            cameraCaptureSession.stopRepeating()
            startPreview()
        }
    }

    fun stopRecordSync(picCaptureListener: PictureCaptureListener) {
        pictureCaptureListener = picCaptureListener
        takePhoto(startRecordId + "_end.jpeg")
        mediaRecorder.stop()
        mediaRecorder.reset()
        cameraCaptureSession.stopRepeating()
        startPreview()
    }
}