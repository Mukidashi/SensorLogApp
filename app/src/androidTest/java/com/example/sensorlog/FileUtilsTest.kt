package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.android.camera.utils.FileUtils

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.text.SimpleDateFormat
import java.util.*

@RunWith(AndroidJUnit4::class)
class FileUtilsTest {

    @Test
    fun getSdcardFileDir_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        assertEquals("/storage/emulated/0/UrbanXMedia", folder.path)
    }

    @Test
    fun getMediaFileDir_isCorrect() {
        val folderUUid = FileUtils.getUUID()
        val fileId = getTxtFileID()!!
        val folderName = FileUtils.getMediaFileDir(InstrumentationRegistry.getInstrumentation().targetContext, fileId)
        assert(folderName.name.equals("${fileId}_${folderUUid}"))
    }

    @Test
    fun validateSavedData_Directory_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        folder.listFiles()?.forEach {
            if (it.isDirectory) {
                val directoryName = it.name
                val directoryId = directoryName.split("_")[0]
                println("Directory name is ${it.name}")
                assertEquals(true, isFormatValid(directoryId, "yyyyMMddHHmmss"))
            } else {
                assertEquals(true, it.name.startsWith("delete_history_"))
            }
        }
    }

    @Test
    fun validateSavedData_GPS_Content_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        folder.listFiles()?.forEach { directory ->
            if (directory.isDirectory) {
                directory.listFiles()?.forEach {
                    if(it.name.contains("_gps")) {
                        assertEquals(true, FileUtils.checkGpsFile(it))
                    }
                }
            }
        }
    }

    @Test
    fun validateSavedData_ACCELERATE_Content_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        folder.listFiles()?.forEach { directory ->
            if (directory.isDirectory) {
                directory.listFiles()?.forEach {
                    if(it.name.contains("_acceleration")) {
                        assertEquals(true, FileUtils.checkSensorFile(it))
                    }
                }
            }
        }
    }

    @Test
    fun validateSavedData_GYRO_Content_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        folder.listFiles()?.forEach { directory ->
            if (directory.isDirectory) {
                directory.listFiles()?.forEach {
                    if(it.name.contains("_gyro")) {
                        assertEquals(true, FileUtils.checkSensorFile(it))
                    }
                }
            }
        }
    }

    @Test
    fun validateSavedData_GPS_ACC_GYRO_TimeStamp_isCorrect() {
        val folder = FileUtils.getSdcardFileDir()
        folder.listFiles()?.forEach { directory ->
            if (directory.isDirectory) {
                directory.listFiles()?.forEach {
                    if(it.name.contains("_gps")
                        || it.name.contains("_gyro")
                        || it.name.contains("_acceleration")) {
                        assertEquals(true, checkTimeStampFormat(it))
                    }
                }
            }
        }
    }

    private fun checkTimeStampFormat(sensorFile: File, format: String = "yyyy-MM-dd HH:mm:ss.SSS"): Boolean {
        var ret = true
        var reader: BufferedReader? = null
        try {
            reader = BufferedReader(FileReader(sensorFile))
            reader.readLine() //ignore first line
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                line?.split(",")?.get(1)?.let {
                    if(!isFormatValid(it, format)) {
                        return false
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("FileUtils", "Exception : $e")
        } finally {
            reader?.close()
        }
        return ret
    }

    private fun getTxtFileID(formatPattern: String = "yyyyMMddHHmmss"): String? {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }

    private fun isFormatValid(input: String, format: String): Boolean {
        val dateFormat = SimpleDateFormat(format)
        dateFormat.isLenient = false

        return try {
            dateFormat.parse(input)
            true
        } catch (e: Exception) {
            false
        }
    }

}