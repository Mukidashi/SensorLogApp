package com.example.sensorlog

import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.camera.utils.FileUtils
import com.example.sensorlog.di.IoDispatcher
import com.example.sensorlog.model.ErrorType
import com.example.sensorlog.model.Future
import com.example.sensorlog.model.Mp4FileMetadata
import com.example.sensorlog.repository.SensorLogApiRepository
import com.example.sensorlog.ui.recorder.VideoRecordViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okio.Buffer
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import kotlin.math.floor

@HiltViewModel
class VideoRecAndCheckViewModel @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    private val sensorLogApiRepository: SensorLogApiRepository
) :
    ViewModel() {

    private val TAG = VideoRecAndCheckViewModel::class.java.simpleName

    private var _isRecording: MutableLiveData<Boolean> = MutableLiveData()
    val isRecording: LiveData<Boolean> = _isRecording

    // record file info list
    private var _recordFileList: MutableLiveData<List<Mp4FileMetadata>> = MutableLiveData(null)
    val recordFileList: LiveData<List<Mp4FileMetadata>> = _recordFileList

    private var _totalSpace: MutableLiveData<Float> = MutableLiveData()
    val totalSpace: LiveData<Float> = _totalSpace

    private var _freeSpace: MutableLiveData<Float> = MutableLiveData()
    val freeSpace: LiveData<Float> = _freeSpace

    // true is checking status, false is check done status
    private val _uiCheckState: MutableLiveData<Boolean> = MutableLiveData()
    val uiCheckState: LiveData<Boolean> = _uiCheckState

    private lateinit var uuidStr: String

    fun setRecordStatus(isRecording: Boolean) {
        _isRecording.value = isRecording
    }

    fun doRefreshRecordFileList(folder: File?) {
        viewModelScope.launch(ioDispatcher) {
            _recordFileList.postValue(getRecordFileList(folder).sortedByDescending { it.name })
            _totalSpace.postValue(FileUtils.getTotalInternalMemorySize())
            _freeSpace.postValue(FileUtils.getAvailableInternalMemorySize())
        }
    }

    fun postRunStartInfo(filePath: String, uuid: String) = viewModelScope.launch(ioDispatcher) {
        /**
        - 走行開始 POST /api/v/1.0/run/start
        - 走行UUID run_id
        - 走行開始時刻 timestamp
        - 画像 image
        - 残り記録時間 remain_time
        - 残り記録バイト数 remain_bytes
        - 記録済み動画バイト数 video_bytes
         */
        val recordFilesVolume =
            FileUtils.getRecordFilesVolume(FileUtils.getSdcardFileDir()).toString()
        val file = File(filePath)
        uuidStr = uuid
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("run_id", uuidStr)
            .addFormDataPart("timestamp", getTimestamp())
            .addFormDataPart(
                "remain_time",
                FileUtils.getAvailableInternalMemorySize().times(1024).div(3.5).div(60).toInt()
                    .toString()
            )
            .addFormDataPart("remain_bytes", FileUtils.getSdcardFreeBytes().toString())
            .addFormDataPart("video_bytes", recordFilesVolume)
            .addFormDataPart("image", file.name, file.asRequestBody(MultipartBody.FORM))
            .build()
        sensorLogApiRepository.postRunStartInfo(requestBody).collect {
            when (it) {
                is Future.Proceeding -> {
                    Log.e(TAG, "app run start info post is proceeding")
                }
                is Future.Success -> {
                    Log.d(TAG, "app run start info post Success value is ${it.value}")
                }
                is Future.Error -> {
                    Log.d(TAG, "app run start info post is ERROR: ${it.error}")
                }
            }
        }
    }

    fun postRunFinishInfo(
        filePath: String,
        gpsInfo: String,
        maInfo: String,
        mgInfo: String,
        gpsFile: File,
        maFile: File,
        mgFile: File
    ) =
        viewModelScope.launch(ioDispatcher) {
            /**
            - 走行UUID run_id
            - 走行終了時刻 timestamp
            - GPS gps_timestamp, gps_time (以下GPSデータのフィールド名参照)
            - 加速度 accelerometer_timestamp, accelerometer_time (以下加速度データのフィールド名参照)
            - ジャイロ gyro_timestamp, gyro_time (以下ジャイロデータのフィールド名参照)
            - 画像 image
            - 動画、GPS、加速度、ジャイロそれぞれの保存状況（成功/失敗） video_status, gps_status, accelerometer_status, gyro_status
            - 動画、GPS、加速度、ジャイロそれぞれのAndroid上で保存完了した時刻 video_status, gps_status, accelerometer_status, gyro_timestamp
            - 残り記録時間 remain_time
            - 残り記録バイト数 remain_bytes
            - 記録済み動画バイト数 video_bytes
             */
            val recordFilesVolume =
                FileUtils.getRecordFilesVolume(FileUtils.getSdcardFileDir()).toString()
            val file = File(filePath)
            val requestBody = MultipartBody.Builder().apply {
                setType(MultipartBody.FORM)
                addFormDataPart("run_id", uuidStr)
                addFormDataPart("timestamp", getTimestamp())

                val gpsFields = VideoRecordViewModel.gpsHeaderString.split(",")
                val gpsValue = gpsInfo.split(",")
                for (i in gpsFields.indices) {
                    if (i == 0) continue
                    addFormDataPart("gps_" + gpsFields[i], gpsValue[i])
                }

                val accAndGyroFields = VideoRecordViewModel.accAndGyroHeaderString.split(",")
                val maValue = maInfo.split(",")
                for (i in accAndGyroFields.indices) {
                    if (i == 0) continue
                    addFormDataPart("accelerometer_" + accAndGyroFields[i], maValue[i])
                }

                val mgValue = mgInfo.split(",")
                for (i in accAndGyroFields.indices) {
                    if (i == 0) continue
                    addFormDataPart("gyro_" + accAndGyroFields[i], mgValue[i])
                }

                addFormDataPart("video_status", FileUtils.mp4SaveStatus(gpsFile).toString())
                addFormDataPart("gps_status", FileUtils.fileSaveStatus(gpsFile).toString())
                addFormDataPart("accelerometer_status", FileUtils.fileSaveStatus(maFile).toString())
                addFormDataPart("gyro_status", FileUtils.fileSaveStatus(mgFile).toString())

                addFormDataPart(
                    "remain_time",
                    FileUtils.getAvailableInternalMemorySize().times(1024).div(3.5).div(60).toInt()
                        .toString()
                )
                addFormDataPart("remain_bytes", FileUtils.getSdcardFreeBytes().toString())
                addFormDataPart("video_bytes", recordFilesVolume)
                addFormDataPart("image", file.name, file.asRequestBody(MultipartBody.FORM))
            }.build()

            printBodyParam(requestBody)

            sensorLogApiRepository.postRunFinishInfo(requestBody).collect {
                when (it) {
                    is Future.Proceeding -> {
                        Log.d(TAG, "app run finish info post is proceeding")
                    }
                    is Future.Success -> {
                        Log.d(TAG, "app run finish info post Success value is ${it.value}")
                    }
                    is Future.Error -> {
                        Log.e(TAG, "app run finish info post is ERROR: ${it.error}")
                    }
                }
            }
        }

    fun postRunStatusInfo(
        gpsInfo: String,
        maInfo: String,
        mgInfo: String,
        gpsFileLength: Long,
        maFileLength: Long,
        mgFileLength: Long,
        serialNumber: Int
    ) =
        viewModelScope.launch(ioDispatcher) {
            /**
            - 走行UUID run_id
            - 走行内での通番 serial
            - GPS gps_timestamp, gps_time (以下GPSデータのフィールド名参照)
            - 加速度 accelerometer_timestamp, accelerometer_time (以下加速度データのフィールド名参照)
            - ジャイロ gyro_timestamp, gyro_time (以下ジャイロデータのフィールド名参照)
             */
            val requestBody = MultipartBody.Builder().apply {
                setType(MultipartBody.FORM)
                addFormDataPart("run_id", uuidStr)
                addFormDataPart("serial", serialNumber.toString())

                val gpsFields = VideoRecordViewModel.gpsHeaderString.split(",")
                val gpsValue = gpsInfo.split(",")
                for (i in gpsFields.indices) {
                    if (i == 0) {
                        continue
                    }
                    addFormDataPart("gps_" + gpsFields[i], gpsValue[i])
                }
                addFormDataPart("gps_file_size", gpsFileLength.toString())

                val accAndGyroFields = VideoRecordViewModel.accAndGyroHeaderString.split(",")
                val maValue = maInfo.split(",")
                for (i in accAndGyroFields.indices) {
                    if (i == 0) {
                        continue
                    }
                    addFormDataPart("accelerometer_" + accAndGyroFields[i], maValue[i])
                }
                addFormDataPart("accelerometer_file_size", maFileLength.toString())

                val mgValue = mgInfo.split(",")
                for (i in accAndGyroFields.indices) {
                    if (i == 0) {
                        continue
                    }
                    addFormDataPart("gyro_" + accAndGyroFields[i], mgValue[i])
                }
                addFormDataPart("gyro_file_size", mgFileLength.toString())
            }.build()

            printBodyParam(requestBody)

            sensorLogApiRepository.postRunStatusInfo(requestBody).collect {
                when (it) {
                    is Future.Proceeding -> {
                        Log.d(TAG, "app run status info post is proceeding")
                    }
                    is Future.Success -> {
                        Log.d(TAG, "app run status info post Success value is ${it.value}")
                    }
                    is Future.Error -> {
                        Log.e(TAG, "app run status info post is ERROR: ${it.error}")
                    }
                }
            }
        }

    fun deleteFileInfo(uuidStr: String) = viewModelScope.launch(ioDispatcher) {
        val requestBody = MultipartBody.Builder().apply {
            setType(MultipartBody.FORM)
            addFormDataPart("timestamp", getTimestamp())
        }.build()

        sensorLogApiRepository.deleteFileInfo(uuidStr, requestBody).collect {
            when (it) {
                is Future.Proceeding -> {
                    Log.d(TAG, "delete file info is proceeding, uuid is $uuidStr")
                }
                is Future.Success -> {
                    Log.d(TAG, "delete file info is Success value is ${it.value}")
                }
                is Future.Error -> {
                    Log.e(TAG, "delete file info is ERROR: ${it.error}")
                }
            }
        }
    }

    fun checkResult(gpsFile: File, accelerationFile: File, gyroFile: File) =
        viewModelScope.launch(ioDispatcher) {
            _uiCheckState.postValue(true)
            val errorStr = StringBuilder()
            if(!FileUtils.checkGpsFile(gpsFile)) errorStr.append("Gps File check has deficiency; ")
            if(!FileUtils.checkSensorFile(accelerationFile)) errorStr.append("Acceleration File check has deficiency; ")
            if(!FileUtils.checkSensorFile(gyroFile)) errorStr.append("Gyro File check has deficiency.")
            if(errorStr.toString().isNotEmpty()) {
                postErrorInfo(ErrorType.RUNNING_END_ERROR.ordinal, errorStr.toString())
            }
            _uiCheckState.postValue(false)
        }

    fun checkLastLine(currentTimeMillis: Long, gpsFile: File, accelerationFile: File, gyroFile: File) =
        viewModelScope.launch(ioDispatcher) {
            val errorStr = StringBuilder()
            if(!FileUtils.checkLastLine(currentTimeMillis, gpsFile)) errorStr.append("Gps File check last line error; ")
            if(!FileUtils.checkLastLine(currentTimeMillis, accelerationFile)) errorStr.append("Acceleration File check last line error; ")
            if(!FileUtils.checkLastLine(currentTimeMillis, gyroFile)) errorStr.append("Gyro File check last line error; ")

            if(errorStr.toString().isNotEmpty()) {
                postErrorInfo(ErrorType.RUNNING_END_ERROR.ordinal, errorStr.toString())
            }
        }

    private fun printBodyParam(requestBody: MultipartBody) {
        val params = mutableMapOf<String, String>()
        requestBody.parts.forEach { part ->
            val body = part.body
            part.headers?.let {
                val header = it.value(0)
                val split = header.replace(" ", "")
                    .replace("\"", "").split(";")
                when (split.size) {
                    2 -> {
                        val keys = split[1].split("=")
                        if (keys.size > 1 && body.contentLength() < 2048) {
                            val key = keys[1]
                            val buffer = Buffer()
                            body.writeTo(buffer)
                            val value = buffer.readUtf8()
                            params[key] = value
                        }
                    }
                }
            }
        }

        Log.e(TAG, "$params")
    }

    fun postErrorInfo(type: Int, error: String) = viewModelScope.launch(ioDispatcher) {
        val timestamp = getTimestamp()
        val requestBody = MultipartBody.Builder().apply {
            setType(MultipartBody.FORM)
            addFormDataPart("type", type.toString())
            addFormDataPart("message", error)
            addFormDataPart("timestamp", timestamp)
        }.build()
        Log.e(TAG, "post Error Info, type is $type, error is $error, timestamp is $timestamp")
        sensorLogApiRepository.postErrorInfo(requestBody).collect {
            when (it) {
                is Future.Proceeding -> {
                    Log.d(TAG, "app post error info is proceeding")
                }
                is Future.Success -> {
                    Log.d(TAG, "app post error info Success value is ${it.value}")
                }
                is Future.Error -> {
                    Log.e(TAG, "app post error info is ERROR: ${it.error}")
                }
            }
        }
    }

    fun getRecordFileList(folder: File?): List<Mp4FileMetadata> {
        val fileList = ArrayList<Mp4FileMetadata>()
        folder?.listFiles()?.forEach {
            if (it.isDirectory) {
                fileList.addAll(getRecordFileList(it))
            } else {
                if (it.name.endsWith(".mp4")) {
                    getMp4FileMetadata(it)?.let { fileMateData ->
                        fileList.add(fileMateData)
                    }
                }
            }
        }
        return fileList
    }

    fun recordDeleteFileInfo(userName: String, folderName: String) {
        viewModelScope.launch(ioDispatcher) {
            val bufferedWriter = BufferedWriter(FileWriter(FileUtils.getDeleteHistoryFile(userName), true))
            try {
                bufferedWriter.write(getTimestamp()+", "+folderName)
                bufferedWriter.newLine()
            } catch (e: Exception) {
                Log.e(TAG, e.toString())
            } finally {
                bufferedWriter.close()
            }
        }
    }

    private fun getMp4FileMetadata(item: File): Mp4FileMetadata? {
        MediaMetadataRetriever().run {
            try {
                setDataSource(item.path)
            } catch (e: RuntimeException) {
                return null
            }
            val duration = extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLong()!!.div(1000.0)
            val fps = extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                ?.toInt()
                ?.div(duration)?.toInt().toString()

            return Mp4FileMetadata(
                frameAtTime,
                item.name,
                item.path,
                floor(duration + 0.5).toInt().toString(),
                extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH),
                extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT),
                fps,
                (item.length() / (1024 * 1024)).toString(),
                SimpleDateFormat(
                    "MM-dd HH:mm:ss", Locale.JAPAN
                ).format(item.lastModified())
            )
        }
    }

    private fun getTimestamp(formatPattern: String = "yyyy-MM-dd HH:mm:ss.SSS"): String {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }

    override fun onCleared() {
        super.onCleared()
    }

    fun checkStorage(): Boolean {
        FileUtils.getAvailableInternalMemorySize().let {
            if(it <= 1) {
                return false
            }
        }
        return true
    }
}

