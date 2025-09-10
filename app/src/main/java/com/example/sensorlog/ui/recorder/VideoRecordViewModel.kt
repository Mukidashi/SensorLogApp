package com.example.sensorlog.ui.recorder

import androidx.lifecycle.ViewModel
import com.example.sensorlog.util.LocationLiveData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class VideoRecordViewModel @Inject constructor(
    val locationLiveData: LocationLiveData
) :
    ViewModel() {

    companion object {
        const val gpsHeaderString ="id,timestamp,time,latitude,longitude,accuracy,speed,bearing,altitude"
        const val accAndGyroHeaderString ="id,timestamp,time,x,y,z"
    }

    fun startLocationUpdates() {
        locationLiveData.start()
    }

    fun stopLocationUpdates() {
        locationLiveData.stop()
    }

    fun instanceBufferedWriter(file: File): BufferedWriter {
        val fileWriter = FileWriter(file, true)
        return BufferedWriter(fileWriter)
    }

    fun writeTextToFile(text: String, bufferedWriter: BufferedWriter) {
        bufferedWriter.append(text)
        bufferedWriter.newLine()
        bufferedWriter.flush()
    }

    fun closeBufferedWriter(bufferedWriter: BufferedWriter) {
        bufferedWriter.close()
    }

    fun getTimestamp(formatPattern: String = "yyyy-MM-dd HH:mm:ss.SSS"): String? {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }

    fun getTxtFileID(formatPattern: String = "yyyyMMddHHmmss"): String? {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }
}
