package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.archive

import androidx.lifecycle.ViewModel
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.util.LocationLiveData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.*
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class RecorderViewModel @Inject constructor(val locationLiveData: LocationLiveData) :
    ViewModel() {
    fun startLocationUpdates() {
        locationLiveData.start()
    }

    fun stopLocationUpdates() {
        locationLiveData.stop()
    }

    fun instanceBufferedWriter(filePath: Path): BufferedWriter {
        val file = File(filePath.toString())
        val fileWriter = FileWriter(file, true)
        return BufferedWriter(fileWriter)
    }

    fun writeTextToFile(text: String, bufferedWriter: BufferedWriter) {
        bufferedWriter.append(text)
        bufferedWriter.newLine()
    }

    fun closeBufferedWriter(bufferedWriter: BufferedWriter) {
        bufferedWriter.close()
    }

    fun getTimestamp(formatPattern: String = "yyyy/MM/dd HH:mm:ss.SSS"): String? {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }

//    fun bufferedWriter(text: String, locationFilePath: Path) {
//        try {
//            Files.newBufferedWriter(
//                locationFilePath,
//                StandardCharsets.UTF_8,
//                StandardOpenOption.CREATE,
//                StandardOpenOption.APPEND
//            ).use { bw ->
//                PrintWriter(bw, true).use { pw ->
//                    pw.println(
//                        text
//                    )
//                }
//            }
//        } catch (e: IOException) {
//            e.printStackTrace()
//        }
//    }
}