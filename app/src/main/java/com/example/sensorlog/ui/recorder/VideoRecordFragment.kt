package com.example.sensorlog.ui.recorder

import android.app.AlertDialog
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.SurfaceHolder
import android.view.View
import android.view.View.OnClickListener
import android.widget.TextView
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import com.example.android.camera.utils.ButtonClickUtils
import com.example.android.camera.utils.FileUtils
import com.example.sensorlog.R
import com.example.sensorlog.VideoRecAndCheckViewModel
import com.example.sensorlog.VideoRecordAndCheckActivity
import com.example.sensorlog.camera2.CameraCapture
import com.example.sensorlog.databinding.FragmentVideoRecordBinding
import com.example.sensorlog.model.ErrorType
import com.example.sensorlog.ui.BaseFragment
import dagger.hilt.android.AndroidEntryPoint
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.locks.ReentrantLock
import javax.inject.Inject
import kotlin.math.abs

@AndroidEntryPoint
class VideoRecordFragment :
    BaseFragment<FragmentVideoRecordBinding>(FragmentVideoRecordBinding::inflate), OnClickListener,
    SensorEventListener {

    companion object {
        var gpsId: Long = 1
        var accelerateId: Long = 1
        var gyroId: Long = 1
        var serial: Int = 1
    }

    private var uuidString: String? = null

    private lateinit var gpsFile: File
    private lateinit var accelerationFile: File
    private lateinit var gyroFile: File
    private var isEncodeSurfaceViewCreated: Boolean = false
    private var isRecording: Boolean = false

    private val viewModel: VideoRecordViewModel by viewModels()
    private val videoRecAndCheckViewModel: VideoRecAndCheckViewModel by activityViewModels()

    @Inject
    lateinit var capture: CameraCapture

    @Inject
    lateinit var progressDismissDialog: ProgressDismissDialog

    private var timer: Timer? = null

    // 位置情報設定
    private var currentLocation: Location? = null
    private var locationBufferedWriter: BufferedWriter? = null
    private var locationInfoString: String? = null

    // センサー情報
    private lateinit var sensorManager: SensorManager

    // 加速度センサー
    private var maSensor: Sensor? = null
    private lateinit var maBufferedWriter: BufferedWriter
    private var maInfoString: String? = null

    // ジャイロセンサー
    private var mgSensor: Sensor? = null
    private lateinit var mgBufferedWriter: BufferedWriter
    private var mgInfoString: String? = null

    override fun onPause() {
        super.onPause()
        Log.e(TAG, "VideoRecordFragment onPause()")
        timer?.cancel()
        sensorManager.unregisterListener(this)
    }

    override fun onResume() {
        super.onResume()
        Log.e(TAG, "VideoRecordFragment onResume()")
        FileUtils.getAvailableInternalMemorySize().let {
            if (it < 75 && it > 1) {
                popLess75GbAlterDialog((it - 1.0f).times(1024).div(3.5).div(60).toInt())
            } else if(it <= 1) {
                popLess1GbAlterDialog()
            }
        }
    }

    override fun setUpViewsAndObserve(view: View) {
        super.setUpViewsAndObserve(view)
        binding.previewSurfaceView.holder.addCallback(surfaceViewCallBack)
        binding.startRecordBtn.setOnClickListener(this)

        sensorManager = requireActivity().getSystemService(Context.SENSOR_SERVICE) as SensorManager
        maSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        mgSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        videoRecAndCheckViewModel.uiCheckState.observe(viewLifecycleOwner) { isChecking ->
            if (isChecking) {
                progressDismissDialog.startLoadingDialog()
            } else {
                progressDismissDialog.dismissDialog()
            }
        }

        viewModel.run {
            locationLiveData.observe(viewLifecycleOwner) {
                locationBufferedWriter?.let { writer ->
                    currentLocation = it
                    binding.gpsTextView.text =
                        StringBuilder().append("la: ").append(getScaled12BigDecimal(it.latitude))
                            .append(" ; lg: ").append(getScaled12BigDecimal(it.longitude))
                            .append(" ; al: ").append(getScaled12BigDecimal(it.altitude)).toString()
                    locationInfoString = (gpsId++).toString() + "," +
                            viewModel.getTimestamp() + "," + it.time + "," + getScaled12BigDecimal(
                        it.latitude
                    ) + "," + getScaled12BigDecimal(
                        it.longitude
                    ) + "," + getScaled12BigDecimal(it.accuracy.toDouble()) + "," + getScaled12BigDecimal(
                        it.speed.toDouble()
                    ) + "," + getScaled12BigDecimal(
                        it.bearing.toDouble()
                    ) + "," + getScaled12BigDecimal(it.altitude)

                    writeToFile(locationInfoString!!, writer)
                }
            }
        }
    }

    private val surfaceViewCallBack = object : SurfaceHolder.Callback {
        private val lock = ReentrantLock()

        override fun surfaceCreated(holder: SurfaceHolder) {
            lock.lock()
            try {
                Log.e(
                    TAG,
                    "$TAG SurfaceView surfaceCreated. $locationInfoString - $maInfoString - $mgInfoString"
                )
                isEncodeSurfaceViewCreated = true
                capture.setupCamera(holder.surface)
                capture.connectCamera()

                if (gyroId > 1 && accelerateId > 1 && gpsId > 1) {
                    // from background to foreground
                    Thread.sleep(1000)
                    startVideoRecord()
                }
            } finally {
                lock.unlock()
            }
        }

        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            Log.e(TAG, "$TAG SurfaceView width is $width, height is $height")
        }

        override fun surfaceDestroyed(holder: SurfaceHolder) {
            lock.lock()
            try {
                Log.e(TAG, "$TAG SurfaceView Destroyed")
                isEncodeSurfaceViewCreated = false
                capture.closeCameraSync()
            } finally {
                lock.unlock()
            }
        }
    }

    override fun onClick(v: View?) {
        when (v?.id) {
            R.id.startRecordBtn -> if (!ButtonClickUtils.isFastClick()) startVideoRecord()
        }
    }

    private fun startVideoRecord() {
        if (isRecording) {
            // stop record
            isRecording = false
            binding.startRecordBtn.setBackgroundResource(R.drawable.video_record_start_button_selector)
            binding.recordingIcon.visibility = View.GONE
            binding.gpsTextView.visibility = View.GONE
            stopRecording()
        } else {
            // start record
            isRecording = true
            startRecording()
            binding.startRecordBtn.setBackgroundResource(R.drawable.video_record_stop_button_selector)
            binding.recordingIcon.visibility = View.VISIBLE
            binding.gpsTextView.visibility = View.VISIBLE
        }
        videoRecAndCheckViewModel.setRecordStatus(isRecording)
    }

    private fun startRecording() {
        uuidString = FileUtils.getUUID()
        val id = viewModel.getTxtFileID()
        val fileCreateMillis = System.currentTimeMillis()
        val fileCreateNanoTime = SystemClock.elapsedRealtimeNanos()
        sensorManager.run {
            registerListener(this@VideoRecordFragment, maSensor, SensorManager.SENSOR_DELAY_FASTEST)
            registerListener(this@VideoRecordFragment, mgSensor, SensorManager.SENSOR_DELAY_FASTEST)
        }
        capture.startRecord(id!!, "$id.mp4", object : CameraCapture.CapFirstFrameListener {
            override fun onSensorTimeStampAvailable(timeStamp: Long) {
                val frameInterval = (timeStamp - fileCreateNanoTime) / 1_000_000
                val bufferedWriter = BufferedWriter(
                    FileWriter(
                        File(
                            FileUtils.getMediaFileDir(context, id),
                            "${id}_video.txt"
                        ), false
                    )
                )
                bufferedWriter.append(
                    "${
                        SimpleDateFormat("yyyy/MM/dd HH:mm:ss.SSS", Locale.JAPAN).format(
                            fileCreateMillis + frameInterval
                        )
                    } $timeStamp\n"
                )
                bufferedWriter.close()
            }
        }, object : CameraCapture.PictureCaptureListener {
            override fun onPictureCaptureFinish(filePath: String) {
                videoRecAndCheckViewModel.postRunStartInfo(filePath, uuidString!!)
                timer = Timer()
                timer?.schedule(object : TimerTask() {
                    override fun run() {
                        videoRecAndCheckViewModel.postRunStatusInfo(
                            locationInfoString!!,
                            maInfoString!!,
                            mgInfoString!!,
                            gpsFile.length(),
                            accelerationFile.length(),
                            gyroFile.length(),
                            serial++
                        )

                        if (!videoRecAndCheckViewModel.checkStorage()) {
                            activity?.runOnUiThread {
                                toast("保存容量が無くなったので撮影を停止しました!")
                                startVideoRecord()
                                popLess1GbAlterDialog()
                            }
                        }
                    }
                }, 30000, 30000)
            }
        })

        gpsFile = File(FileUtils.getMediaFileDir(context, id!!), "${id}_gps.txt")
        locationBufferedWriter = viewModel.instanceBufferedWriter(gpsFile)
        writeToFile(VideoRecordViewModel.gpsHeaderString, locationBufferedWriter!!)

        accelerationFile =
            File(FileUtils.getMediaFileDir(context, id), "${id}_acceleration.txt")
        maBufferedWriter = viewModel.instanceBufferedWriter(accelerationFile)
        writeToFile(VideoRecordViewModel.accAndGyroHeaderString, maBufferedWriter)

        gyroFile = File(FileUtils.getMediaFileDir(context, id), "${id}_gyro.txt")
        mgBufferedWriter = viewModel.instanceBufferedWriter(gyroFile)
        writeToFile(VideoRecordViewModel.accAndGyroHeaderString, mgBufferedWriter)

        viewModel.startLocationUpdates()
    }

    private fun stopRecording() {
        viewModel.stopLocationUpdates()
        viewModel.closeBufferedWriter(locationBufferedWriter!!)
        locationBufferedWriter = null
        viewModel.closeBufferedWriter(maBufferedWriter)
        viewModel.closeBufferedWriter(mgBufferedWriter)
        sensorManager.unregisterListener(this)

        capture.stopRecord(object : CameraCapture.PictureCaptureListener {
            override fun onPictureCaptureFinish(filePath: String) {
                videoRecAndCheckViewModel.postRunFinishInfo(
                    filePath,
                    locationInfoString!!,
                    maInfoString!!,
                    mgInfoString!!,
                    gpsFile,
                    accelerationFile,
                    gyroFile
                )
                if (!FileUtils.mp4SaveStatus(gpsFile)) {
                    videoRecAndCheckViewModel.postErrorInfo(
                        ErrorType.RUNNING_END_ERROR.ordinal,
                        "mp4 file status has error"
                    )
                }
                timer?.cancel()
            }
        })

        gpsId = 1
        accelerateId = 1
        gyroId = 1
        serial = 1
        uuidString = null

        videoRecAndCheckViewModel.checkResult(gpsFile, accelerationFile, gyroFile)
        val finishTimeStamp = System.currentTimeMillis()
        videoRecAndCheckViewModel.checkLastLine(
            finishTimeStamp,
            gpsFile,
            accelerationFile,
            gyroFile
        )
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                maInfoString = StringBuilder(accelerateId++.toString()).append(",")
                    .append(viewModel.getTimestamp().toString()).append(",")
                    .append(event.timestamp)
                    .append(",").append(getScaled12BigDecimal(event.values[0].toDouble()))
                    .append(",").append(getScaled12BigDecimal(event.values[1].toDouble()))
                    .append(",").append(getScaled12BigDecimal(event.values[2].toDouble()))
                    .toString()
                writeToFile(
                    maInfoString!!,
                    maBufferedWriter
                )
            }
            Sensor.TYPE_GYROSCOPE -> {
                mgInfoString = StringBuilder(gyroId++.toString()).append(",")
                    .append(viewModel.getTimestamp().toString()).append(",")
                    .append(event.timestamp)
                    .append(",").append(getScaled12BigDecimal(event.values[0].toDouble()))
                    .append(",").append(getScaled12BigDecimal(event.values[1].toDouble()))
                    .append(",").append(getScaled12BigDecimal(event.values[2].toDouble()))
                    .toString()
                writeToFile(
                    mgInfoString!!,
                    mgBufferedWriter
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
        // センサー精度が変更されたときに発生するイベント
    }

    private fun writeToFile(content: String, bufferedWriter: BufferedWriter) {
        try {
            viewModel.writeTextToFile(content, bufferedWriter)
        } catch (e: IOException) {
            videoRecAndCheckViewModel.postErrorInfo(ErrorType.RUNNING_ERROR.ordinal, e.toString())
            activity?.runOnUiThread {
                toast("write to file IOException occurred!!")
                startVideoRecord()
            }
        }
    }

    private fun getScaled12BigDecimal(v: Double): String {
        return DecimalFormat("#.############").format(v)
    }

    private fun getTotal17DigitBigDecimal(v: Double): String {
        val scale = BigDecimal.valueOf(abs(v)).toString().split(".")[0].length
        return BigDecimal.valueOf(v).setScale(17 - scale, RoundingMode.HALF_UP).toString()
    }

    private fun popLess75GbAlterDialog(minutes: Int) {
        AlertDialog.Builder(context)
            .setView(
                LayoutInflater.from(requireContext()).inflate(R.layout.alarm_dialog, null).apply {
                    findViewById<TextView>(R.id.message).text =
                        getString(R.string.alarm_less_75_GB).format(minutes)
                }).setCancelable(false).setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }.create().show()
    }

    private fun popLess1GbAlterDialog() {
        AlertDialog.Builder(context)
            .setView(
                LayoutInflater.from(requireContext()).inflate(R.layout.alarm_less_1gb_dialog, null)
            )
            .setCancelable(false).setPositiveButton(getString(R.string.video_check)) { dialog, _ ->
                (activity as VideoRecordAndCheckActivity).showVideoCheckUI()
                dialog.dismiss()
            }.create().show()
    }
}