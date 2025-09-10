package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.archive

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.*
import android.hardware.camera2.params.DynamicRangeProfiles
import android.hardware.camera2.params.OutputConfiguration
import android.location.Location
import android.media.MediaFormat
import android.media.MediaRecorder
import android.os.*
import android.util.Log
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.android.camera.utils.getPreviewOutputSize
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.R
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.databinding.FragmentRecorderBinding
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.util.PermissionListener
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.util.RoadmanagerRoadSurfaceConditionSurveyPermissionObserver
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.*
import java.nio.file.Path
import java.nio.file.Paths
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.math.abs


@AndroidEntryPoint
class RecorderFragment : Fragment(), SensorEventListener {
    companion object {
        private val TAG = RecorderFragment::class.java.simpleName
        fun newInstance() = RecorderFragment()
        private var fileCreateNanoTime: Long = System.nanoTime()
        private var fileCreateMillis: Long = System.currentTimeMillis()
        private var fileCreateStr: String = ""
        private fun createFile(context: Context, ext_dir:String, extension: String):File{
            val sdf = SimpleDateFormat("yyyy-MMdd-HHmm-ssSSS", Locale.JAPAN)
//            val ext_dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
            fileCreateMillis = System.currentTimeMillis()
            fileCreateNanoTime = SystemClock.elapsedRealtimeNanos()
            fileCreateStr = "${sdf.format(Date())}.$extension"
            return File(ext_dir, fileCreateStr)
        }
        private const val MIN_REQUIRED_RECORDING_TIME_MILLIS: Long = 1000L
    }

    @Inject
    lateinit var locationPermissionObserver: RoadmanagerRoadSurfaceConditionSurveyPermissionObserver

    private val viewModel: RecorderViewModel by viewModels()
    private var _binding: FragmentRecorderBinding? = null
    private val binding get() = _binding!!

    private var recordFlag = false

    // 位置情報設定
    private var currentLocation: Location? = null
    private lateinit var locationOutputFilePath: String
    private lateinit var locationFilePath: Path
    private lateinit var locationBufferedWriter: BufferedWriter

    // センサー情報
    private lateinit var sensorManager: SensorManager
    // 加速度センサー
    private var maSensor: Sensor? = null
    private lateinit var maSensorOutputFilePath: String
    private lateinit var maSensorFilePath: Path
    private lateinit var maBufferedWriter: BufferedWriter
    // ジャイロセンサー
    private var mgSensor: Sensor? = null
    private lateinit var mgSensorOutputFilePath: String
    private lateinit var mgSensorFilePath: Path
    private lateinit var mgBufferedWriter: BufferedWriter

    //Camera
    private var cam_width: Int = 1920
    private var cam_height: Int = 1080
    private var cam_fps: Int = 30
    private var bitRate: Int = 30_000_000
    private var iframeInterval: Int = 5
    private var useOIS: Boolean = true
    private var focusDist: Float = 0.0f
    private var dynamicRange: Long = DynamicRangeProfiles.STANDARD

    private lateinit var pipeline: Pipeline
    private lateinit var cameraManager: CameraManager
    private lateinit var characteristics: CameraCharacteristics
    private lateinit var encoder : EncoderWrapper
    private lateinit var encoderSurface: Surface

    private lateinit var cap_session: CameraCaptureSession
    private lateinit var camera: CameraDevice
    private lateinit var camera_id : String
    private val cameraThread = HandlerThread("CameraThread").apply{start()}
    private val cameraHandler = Handler(cameraThread.looper)
//    private val previewRequest: CaptureRequest? by lazy{
//        pipeline.createPreviewRequest(cap_session)
//    }
//    private val recordRequest: CaptureRequest by lazy{
//        pipeline.createRecordRequest(cap_session, useOIS, focusDist)
//    }
    private lateinit var previewRequest: CaptureRequest
    private lateinit  var recordRequest: CaptureRequest
    private var bCapFirstFrame: Boolean  = false
    private var FirstTimeStamp: Long = 0L

    private var recordingStartMillis: Long = 0L
    @Volatile
    private var recordingStarted = false
    @Volatile
    private var recordingComplete = false
    private val cvRecordingStarted = ConditionVariable(false)
    private val cvRecordingComplete = ConditionVariable(false)
    private val videoOutName: File by lazy{
        createFile(requireContext(),getOutputDirectory().path,"mp4")
    }



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentRecorderBinding.inflate(layoutInflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sensorManager = requireActivity().getSystemService(Context.SENSOR_SERVICE) as SensorManager
        maSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        mgSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        binding.recordButton.setOnClickListener { tapRecordButton() }

        viewModel.run {
            locationLiveData.observe(viewLifecycleOwner) {
                currentLocation = it
                val insertText = viewModel.getTimestamp() + "," + it.time + "," + it.latitude + "," + it.longitude + "," + it.accuracy + "," + it.speed + "," + it.bearing + "," + it.altitude
                writeTextToFile(insertText, locationBufferedWriter)
            }
        }

        locationPermissionObserver.permissionListener = object : PermissionListener {
            override fun permissionGranted() {
            }

            override fun permissionDenied() {
            }
        }

        initializeCameraSupport()

        binding.viewFinder.holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceDestroyed(holder: SurfaceHolder) {
                pipeline.destroyWindowSurface()
            }

            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

            override fun surfaceCreated(holder: SurfaceHolder){
                val previewSize = getPreviewOutputSize(binding.viewFinder.display, characteristics, SurfaceHolder::class.java)
                Log.d(TAG, "View finder size: ${binding.viewFinder.width} x ${binding.viewFinder.height}")
                Log.d(TAG, "Selected preview size: $previewSize")
                binding.viewFinder.setAspectRatio(previewSize.width, previewSize.height)

                pipeline.setPreviewSize(previewSize)

                // To ensure that size is set, initialize camera in the view's thread
                binding.viewFinder.post {
                    pipeline.createResources(holder.surface)
                    initializeCamera()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (!locationPermissionObserver.checkPermission()) {
            locationPermissionObserver.launch()
        }

        recordFlag = false
    }

    override fun onStop() {
        super.onStop()
        try{
            camera.close()
        } catch (exc: Throwable){
            Log.e(TAG,"Error closing camera",exc)
        }

    }

    override fun onDestroy() {
        recordFlag = false

        stopRecord()
        cap_session.stopRepeating()
        pipeline.clearFrameListener()
        encoder.shutdown()
        pipeline.cleanup()

        cameraThread.quitSafely()
        encoderSurface.release()
        _binding = null
        super.onDestroy()
    }

    private fun tapRecordButton() {
        recordFlag = !recordFlag
        if (recordFlag) {
            startRecord()
        } else {
            stopRecord()
        }
    }

    private fun startRecord() {
        binding.recordText.text = "測定中"

        val id = viewModel.getTimestamp("yyyy-MM-dd-HH-mm-ss")
        viewModel.startLocationUpdates()
        locationOutputFilePath = getOutputDirectory().path + "/" + id + "_gps"  + ".txt"
        locationFilePath = Paths.get(locationOutputFilePath)
        locationBufferedWriter = viewModel.instanceBufferedWriter(locationFilePath)
        val insertHeaderLocation = "timestamp" + "," + "time" + "," + "latitude" + "," + "longitude" + "," + "accuracy" + "," + "speed" + "," + "bearing" + "," + "altitude"
        viewModel.writeTextToFile(insertHeaderLocation, locationBufferedWriter)

        sensorManager.registerListener(this, maSensor, SensorManager.SENSOR_DELAY_FASTEST)
        maSensorOutputFilePath = getOutputDirectory().path + '/' + id + "_acceleration"  + ".txt"
        maSensorFilePath = Paths.get(maSensorOutputFilePath)
        maBufferedWriter = viewModel.instanceBufferedWriter(maSensorFilePath)
        val insertHeaderAcceleration = "timestamp"+ "," + "time" + "," + "x" + "," + "y" + "," + "z"
        viewModel.writeTextToFile(insertHeaderAcceleration, maBufferedWriter)

        sensorManager.registerListener(this, mgSensor, SensorManager.SENSOR_DELAY_FASTEST)
        mgSensorOutputFilePath = getOutputDirectory().path + '/' + id + "_gyro"  + ".txt"
        mgSensorFilePath = Paths.get(mgSensorOutputFilePath)
        mgBufferedWriter = viewModel.instanceBufferedWriter(mgSensorFilePath)
        val insertHeaderGyro = "timestamp"+ "," + "time" + "," + "x" + "," + "y" + "," + "z"
        viewModel.writeTextToFile(insertHeaderGyro, mgBufferedWriter)

//        createFile(requireContext(),"mp4")
        encoder.setOutputFile(createFile(requireContext(),getOutputDirectory().path,"mp4"))
        requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        recordingStarted = true
        encoder.start()
        cvRecordingStarted.open()
        pipeline.startRecording()

        bCapFirstFrame = false
        if(previewRequest != null){
            cap_session.setRepeatingRequest(recordRequest,
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(session: CameraCaptureSession,
                                                    request: CaptureRequest,
                                                    result: TotalCaptureResult) {
                        if (isCurrentlyRecording()) {
                            encoder.frameAvailable()

                            if(!bCapFirstFrame){
                                bCapFirstFrame = true
                                FirstTimeStamp = result.get(CaptureResult.SENSOR_TIMESTAMP)!!
                            }
                        }
                    }
                }, cameraHandler)
        }
        recordingStartMillis = System.currentTimeMillis()
        Log.d("CAP_CHECK","start recording")

    }

    private fun stopRecord() {
        viewModel.stopLocationUpdates()
        viewModel.closeBufferedWriter(locationBufferedWriter)
        viewModel.closeBufferedWriter(maBufferedWriter)
        viewModel.closeBufferedWriter(mgBufferedWriter)
        binding.recordText.text = "測定してませーん"
        sensorManager.unregisterListener(this)

        cvRecordingStarted.block()
        encoder.waitForFirstFrame()

        cap_session.stopRepeating()
        pipeline.stopRecording()

        cvRecordingComplete.block()


        requireActivity().requestedOrientation =
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        val elapsedTimeMillis = System.currentTimeMillis() - recordingStartMillis
        if (elapsedTimeMillis < MIN_REQUIRED_RECORDING_TIME_MILLIS) {
            Log.d("Delay",(MIN_REQUIRED_RECORDING_TIME_MILLIS -elapsedTimeMillis).toString())
            Handler(Looper.getMainLooper()).postDelayed( {}, MIN_REQUIRED_RECORDING_TIME_MILLIS -elapsedTimeMillis)
        }
        encoder.stop()
        recordingStarted = false

        Log.d("CAP_CHECK","stop recording")

        val frameInterval = (FirstTimeStamp - fileCreateNanoTime)/1_000_000
        val sdfStr: String =  SimpleDateFormat("yyyy-MM-dd-HH-mm-ss", Locale.JAPAN).format(
            fileCreateMillis +frameInterval)
        val fileWriter = FileWriter(File(getOutputDirectory().path + "/" + sdfStr + "_video"  + ".txt"), false)
        val bufferedWriter = BufferedWriter(fileWriter)
        bufferedWriter.append("${SimpleDateFormat("yyyy/MM/dd HH:mm:ss.SSS", Locale.JAPAN).format(
            fileCreateMillis +frameInterval)} ${FirstTimeStamp}\n")
        bufferedWriter.close()
//        Log.d("CAP_MODE","FCS:$fileCreateNanoTime FTS:$FirstTimeStamp Int:$frameInterval File:${sdfStr}<-$fileCreateStr")

        //reset for next recording
        previewRequest = pipeline.createPreviewRequest(cap_session)!!
        previewRequest?.let { cap_session.setRepeatingRequest(it,null,cameraHandler) }

        recordRequest = pipeline.createRecordRequest(cap_session, useOIS, focusDist)
        encoder.reinitialize()

    }

    private fun getOutputDirectory(): File {
        val mediaDir = requireActivity().externalMediaDirs.firstOrNull()?.let {
            File(it, resources.getString(R.string.app_name)).apply { mkdirs() }
        }
        return if (mediaDir != null && mediaDir.exists()) mediaDir else requireActivity().filesDir
    }

    /**
     * センサー情報を変わった時に呼ばれる
     * */
    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
//                val begin = System.nanoTime()
                val insertText = viewModel.getTimestamp()+ "," + event.timestamp + "," + event.values[0].toString() + "," + event.values[1].toString() + "," + event.values[2].toString()
                viewModel.writeTextToFile(insertText, maBufferedWriter)
//                val end = System.nanoTime()
//                Log.d("kokoha", "${end-begin}")
            }
            Sensor.TYPE_GYROSCOPE -> {
                val insertText = viewModel.getTimestamp()+ "," + event.timestamp + "," + event.values[0].toString() + "," + event.values[1].toString() + "," + event.values[2].toString()
                viewModel.writeTextToFile(insertText, mgBufferedWriter)
            }
        }
    }

    /**
     * センサー精度が変更されたときに発生するイベント
     * */
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    }

    private fun initializeCameraSupport(){
        val context = requireContext().applicationContext
        cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

        val init_fps = 30
        cam_fps = init_fps
        camera_id = ""

        var minDiff : Int = Int.MAX_VALUE
        for(cid in cameraManager.cameraIdList){
            val charact = cameraManager.getCameraCharacteristics(cid)
            val orient_val = charact.get(CameraCharacteristics.LENS_FACING)!!

            if(orient_val != CameraCharacteristics.LENS_FACING_BACK){
                continue
            }

            val capabilities = charact.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)!!
            val cameraConfig = charact.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!

            if(capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE)){
                val targetClass = MediaRecorder::class.java
                val outSizes = cameraConfig.getOutputSizes(targetClass)
                for(size in outSizes){
                    val secondsPerFrame =
                        cameraConfig.getOutputMinFrameDuration(targetClass, size) /
                                1_000_000_000.0
                    val fps = if(secondsPerFrame > 0) (1.0/secondsPerFrame).toInt() else 0
                    val diff :Int = abs(size.width-1920)+abs(size.height-1080)
                    if(diff < minDiff){
                        minDiff = diff
                        camera_id = cid
                        cam_width = size.width
                        cam_height = size.height
                        if(fps < init_fps){
                            cam_fps = fps
                        } else {
                            cam_fps = init_fps
                        }
                    }
                }
            }
        }

        if(camera_id.length == 0){
            throw IllegalArgumentException("Camera Device Not Found")
        }
        Log.d("CameraSetting","Camera:$cam_width x $cam_height fps:$cam_fps")

        characteristics = cameraManager.getCameraCharacteristics(camera_id!!)

        encoder = createEncoder()

        encoderSurface = encoder.getInputSurface()

        pipeline = SoftwarePipeline(cam_width, cam_height, cam_fps, false,
                characteristics, encoder, binding.viewFinder)
    }

    private fun initializeCamera() = lifecycleScope.launch(Dispatchers.Main){

        // Open the selected camera
        camera = openCamera(cameraManager, camera_id, cameraHandler)

        // Creates list of Surfaces where the camera will output frames
        val targets = pipeline.getTargets()

        // Start a capture session using our open camera and list of Surfaces where frames will go
        cap_session = createCaptureSession(camera, targets!!, cameraHandler)

        // Sends the capture request as frequently as possible until the session is torn down or
        //  session.stopRepeating() is called
        previewRequest = pipeline.createPreviewRequest(cap_session)!!
        recordRequest = pipeline.createRecordRequest(cap_session, useOIS, focusDist)
        if (previewRequest == null) {
            cap_session.setRepeatingRequest(recordRequest, null, cameraHandler)
        } else {
            cap_session.setRepeatingRequest(previewRequest!!, null, cameraHandler)
        }

    }

    private fun createEncoder(): EncoderWrapper {

        val orientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION)!!
        val videoEncoder = MediaFormat.MIMETYPE_VIDEO_AVC

        val outputFile =File(getOutputDirectory().path, "empty.mp4")
        return EncoderWrapper(cam_width,cam_height,bitRate,cam_fps,orientation,
             videoEncoder,-1,-1, iframeInterval,outputFile)
    }

    @SuppressLint("MissingPermission")
    private suspend fun openCamera(manager: CameraManager, cameraId: String, handler: Handler?=null):
            CameraDevice = suspendCancellableCoroutine { cont->
        manager.openCamera(cameraId, object: CameraDevice.StateCallback() {
            override fun onOpened(device: CameraDevice) = cont.resume(device)

            override fun onDisconnected(device: CameraDevice) {
                Log.w(TAG, "Camera $cameraId has been disconnected")
                requireActivity().finish()
            }

            override fun onError(device: CameraDevice, error:Int){
                val msg = when(error) {
                    ERROR_CAMERA_DEVICE -> "Fatal (device)"
                    ERROR_CAMERA_DISABLED -> "Device policy"
                    ERROR_CAMERA_IN_USE -> "Camera in use"
                    ERROR_CAMERA_SERVICE -> "Fatal (service)"
                    ERROR_MAX_CAMERAS_IN_USE -> "Maximum cameras in use"
                    else -> "Unknown"
                }
                val exc = RuntimeException("Camera $cameraId error: ($error) $msg")
                Log.e(TAG, exc.message, exc)
                if (cont.isActive) cont.resumeWithException(exc)
            }
        },handler)
    }

    private fun setupSessionWithDynamicRangeProfile(
        device: CameraDevice,
        targets: List<Surface>,
        handler: Handler? = null,
        stateCallback: CameraCaptureSession.StateCallback
    ): Boolean {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val outputConfigs = mutableListOf<OutputConfiguration>()
            for (target in targets) {
                val outputConfig = OutputConfiguration(target)
                outputConfig.setDynamicRangeProfile(dynamicRange)
                outputConfigs.add(outputConfig)
            }

            device.createCaptureSessionByOutputConfigurations(
                outputConfigs, stateCallback, handler)
            return true
        } else {
            device.createCaptureSession(targets, stateCallback, handler)
            return false
        }
    }

    private fun isCurrentlyRecording(): Boolean {
        return recordingStarted && !recordingComplete
    }

    private suspend fun createCaptureSession(
        device: CameraDevice,
        targets: List<Surface>,
        handler: Handler? = null
    ): CameraCaptureSession = suspendCoroutine { cont ->
        val stateCallback = object: CameraCaptureSession.StateCallback() {
            override fun onConfigured(session: CameraCaptureSession) = cont.resume(session)

            override fun onConfigureFailed(session: CameraCaptureSession) {
                val exc = RuntimeException("Camera ${device.id} session configuration failed")
                Log.e(TAG, exc.message, exc)
                cont.resumeWithException(exc)
            }

            /** Called after all captures have completed - shut down the encoder */
            /** Called after all captures have completed - shut down the encoder */
            override fun onReady(session: CameraCaptureSession) {
                if (!isCurrentlyRecording()) {
                    return
                }

//                recordingComplete = true
//                pipeline.stopRecording()
                cvRecordingComplete.open()
            }
        }

        setupSessionWithDynamicRangeProfile(device, targets, handler, stateCallback)
    }

}