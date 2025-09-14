package com.example.android.camera.utils

import android.content.Context
import android.media.Image
import android.os.Environment
import android.os.StatFs
import android.util.Log
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.FileReader
import java.nio.ByteBuffer
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.*

class FileUtils {
    companion object {

        private var uuidStr: String? = null

        private fun getFileDir(context: Context): File? {
            var filesDir = context.getExternalFilesDir(null)
            if (filesDir == null) {
                filesDir = context.filesDir
            }
            return filesDir
        }

        fun getMediaFileDir(context: Context?, fileId: String): File {
            val urbanXFolder = getSdcardFileDir()
            val recordFolder =
                File(urbanXFolder, if (uuidStr!!.isNotEmpty()) "${fileId}_$uuidStr" else fileId)
            if (!recordFolder.exists()) {
                recordFolder.mkdirs()
            }
            return recordFolder
        }

        fun getUUID(): String? {
            uuidStr = UUID.randomUUID().toString()
            return uuidStr
        }

        fun getMediaFileDirOld(context: Context?): File {
            val fileDir = getFileDir(
                context!!
            )!!
            val wavFileDir = File(fileDir, "media")
            if (!wavFileDir.exists()) {
                wavFileDir.mkdirs()
            }
            return wavFileDir
        }

        fun getSdcardFileDir(): File {
            val filesDir = Environment.getExternalStorageDirectory()
            val urbanXFolder = File(filesDir, "SensorLogOut")
            if (!urbanXFolder.exists()) {
                urbanXFolder.mkdirs()
            }
            return urbanXFolder
        }

        fun getDeleteHistoryFile(userName: String): File {
            val urbanXFolder = getSdcardFileDir()
            val file = File(urbanXFolder, userName)
            if(!file.exists()) {
                val outputStream = FileOutputStream(file)
                try {
                    outputStream.write("timestamp,folder name\n".toByteArray())
                } catch (e: Exception) {
                    Log.e("FileUtils", e.toString())
                } finally {
                    outputStream.close()
                }
            }
            return file
        }

        fun getTotalInternalMemorySize(): Float {
            val path: File = Environment.getExternalStorageDirectory()
            val stat = StatFs(path.path)
            val totalBytes: Long = stat.totalBytes
            return totalBytes * 1.0F / (1024 * 1024 * 1024)
        }

        fun getAvailableInternalMemorySize(): Float {
            val path: File = Environment.getExternalStorageDirectory()
            val stat = StatFs(path.path)
            val availableBytes: Long = stat.freeBytes
            return availableBytes * 1.0F / (1024 * 1024 * 1024)
        }

        fun getSdcardFreeBytes(): Long {
            val path: File = Environment.getExternalStorageDirectory()
            val stat = StatFs(path.path)
            return stat.freeBytes
        }

        fun getRecordFilesVolume(folder: File?): Long {
            var totalBytes = 0L
            folder?.listFiles()?.forEach {
                if (it.isDirectory) {
                    totalBytes += getRecordFilesVolume(it)
                } else {
                    if (it.name.endsWith(".mp4")) totalBytes += it.length()
                }
            }
            return totalBytes
        }

        fun saveJpeg(context: Context, id: String, captureJpegName: String, image: Image): String {
            val buffer: ByteBuffer = image.planes[0].buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)
            val f = File(getMediaFileDir(context, id), captureJpegName)
            val fileOutputStream =
                FileOutputStream(f)
            try {
                fileOutputStream.write(bytes)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                fileOutputStream.close()
                image.close()
            }
            return f.path
        }

        fun mp4SaveStatus(gpsFile: File): Boolean {
            return if (gpsFile.isFile) {
                var ret = false
                val directoryPath = gpsFile.parent
                val fold = File(directoryPath)
                fold.listFiles().forEach {
                    if (it.name.endsWith(".mp4") && it.length() > 0) {
                        ret = true
                    }
                }
                ret
            } else {
                println("$gpsFile is not a file.")
                false
            }
        }

        fun fileSaveStatus(f: File): Boolean {
            return f.isFile && f.length() > 0
        }

        private fun getLastLine(f: File): String? {
            var lastString: String? = null
            var reader: BufferedReader? = null
            try {
                reader = BufferedReader(FileReader(f))
                reader.readLine() //ignore first line
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    lastString = line
                }
            } catch (e: Exception) {
                Log.e("FileUtils", "Exception : $e")
            } finally {
                reader?.close()
            }
            return lastString
        }

        fun checkGpsFile(gpsFile: File, intervalMilliSeconds: Int = 5000): Boolean {
            var firstString: String? = null
            var ret = true
            var reader: BufferedReader? = null
            try {
                reader = BufferedReader(FileReader(gpsFile))
                reader.readLine() //ignore first line
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (firstString == null) {
                        firstString = line
                    } else {
                        val firstData = firstString.split(",")
                        line?.split(",")?.let {
                            if (firstData.size != it.size
                                || it[2].toLong() - firstData[2].toLong() > intervalMilliSeconds
                            ) {
                                ret = false
                                Log.e("FileUtils", "File Name: ${gpsFile.name}")
                                Log.e("FileUtils", "current line is $line \n last line is $firstString \n")
                                val diff = it[2].toLong() - firstData[2].toLong()
                                Log.e("FileUtils", "Difference: $diff")
                                return false
                            }
                            firstString = line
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

        fun checkSensorFile(sensorFile: File, intervalNanoSeconds: Long = 1000000000L): Boolean {
            var firstString: String? = null
            var ret = true
            var reader: BufferedReader? = null
            try {
                reader = BufferedReader(FileReader(sensorFile))
                reader.readLine() //ignore first line
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    if (firstString == null) {
                        firstString = line
                    } else {
                        val firstData = firstString.split(",")
                        val currentData = line?.split(",")
                        if (firstData.size != currentData?.size
                            || currentData[2].toLong() - firstData[2].toLong() > intervalNanoSeconds
                        ) {
                            ret = false
                            break
                        }
                        firstString = line
                    }
                }
            } catch (e: Exception) {
                Log.e("FileUtils", "Exception : $e")
            } finally {
                reader?.close()
            }
            return ret
        }

        fun checkLastLine(currentTimeMillis: Long, file: File): Boolean {
            var ret = true
            val lastLine = getLastLine(file)?.split(",")?.get(1)
            val lastLineTimeStamp = getStringToDate(lastLine)
            Log.d(
                "FileUtils",
                "${file.name} : last line $lastLine, timestamp is $lastLineTimeStamp, current is $currentTimeMillis"
            )
            if (currentTimeMillis - lastLineTimeStamp > 5000) {
                // exception occurred
                ret = false
            }

            return ret
        }

        fun deleteFolder(filePath: String): Pair<String?, Boolean> {
            var ret = false
            val file = File(filePath)
            var folderName: String? = null
            file.parent?.let {
                val folder = File(it)
                if (folder.exists()) {
                    ret = folder.deleteRecursively()
                    if (ret) {
                        folderName = file.parentFile?.name
                    }
                }
            }
            return Pair(folderName, ret)
        }

        private fun getStringToDate(
            dateString: String?,
            pattern: String = "yyyy-MM-dd HH:mm:ss"
        ): Long {
            val dateFormat = SimpleDateFormat(pattern, Locale.JAPAN)
            var date = 0L
            try {
                date = dateFormat.parse(dateString).time
            } catch (e: ParseException) {
                e.printStackTrace()
            }
            return date
        }

        fun getDirectoryList(): List<File> {
            var ret = ArrayList<File>(10)
            getSdcardFileDir().listFiles()?.forEach {
                if (it.isDirectory) {
                    val directoryId = it.name.split("_")[0]
                    if(isFormatValid(directoryId)) {
                        ret.add(it)
                    }
                }
            }

            return ret
        }

        private fun isFormatValid(input: String, format: String = "yyyyMMddHHmmss"): Boolean {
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
}