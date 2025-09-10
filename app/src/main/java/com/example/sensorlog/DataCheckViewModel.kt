package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.android.camera.utils.FileUtils
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.di.IoDispatcher
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.ui.recorder.VideoRecordViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.text.SimpleDateFormat
import javax.inject.Inject

@HiltViewModel
class DataCheckViewModel @Inject constructor(
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) :
    ViewModel() {

    // record file info list
    private var _directoryList: MutableLiveData<List<File>> = MutableLiveData(null)
    val directoryList: LiveData<List<File>> = _directoryList

    private var _isChecking: MutableLiveData<Boolean> = MutableLiveData()
    val isChecking: LiveData<Boolean> = _isChecking

    private var _timeStampCheckResult: MutableLiveData<String> = MutableLiveData()
    val timeStampCheckResult: LiveData<String> = _timeStampCheckResult

    fun doRefreshDirectoryList() {
        viewModelScope.launch(ioDispatcher) {
            if (FileUtils.getDirectoryList().isNotEmpty()) {
                _directoryList.postValue(FileUtils.getDirectoryList())
            }
        }
    }

    fun checkDataFile(file: File) {
        checkGpsAccGyroData(file, StringBuilder())
    }

    private fun checkGpsAccGyroData(directory: File, stringBuilder: StringBuilder) {
        viewModelScope.launch(ioDispatcher) {
            _isChecking.postValue(true)
            stringBuilder.append("Start Checking Directory: ${directory.name}\n")
            stringBuilder.append(">>>>>> \n")
            directory.listFiles()?.forEach {
                if (it.name.contains("_gyro")
                    || it.name.contains("_acceleration")
                ) {
                    _timeStampCheckResult.postValue(
                        stringBuilder.append(
                            checkSavedData(
                                it,
                                VideoRecordViewModel.accAndGyroHeaderString,
                                true
                            )
                        ).toString()
                    )
                } else if (it.name.contains("_gps")) {
                    _timeStampCheckResult.postValue(
                        stringBuilder.append(
                            checkSavedData(
                                it,
                                VideoRecordViewModel.gpsHeaderString
                            )
                        ).toString()
                    )
                }
            }
            _isChecking.postValue(false)
        }
    }

    private fun checkSavedData(sensorFile: File, headString: String, isSensorData: Boolean = false): String {
        var reader: BufferedReader? = null
        try {
            reader = BufferedReader(FileReader(sensorFile))
            val firstLine = reader.readLine()
            val itemTitleArray = firstLine.split(",")
            val saveItemTitleArray = headString.split(",")
            if (itemTitleArray != saveItemTitleArray) {
                return "${sensorFile.name} data items are ERROR \n"
            }
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                line?.split(",")?.let { itemList ->
                    if(itemList.size != saveItemTitleArray.size) {
                        return "\n${sensorFile.name} data items are ERROR \n >>> Data is : $line \n"
                    }

                    if (!isFormatValid(itemList[1], "yyyy-MM-dd HH:mm:ss.SSS")) {
                        return "\n${sensorFile.name} data timestamp is ERROR \n >>> Data is : $line \n"
                    }

                    if(isSensorData && !isDecimal12Digits(itemList)) {
                        return "\n${sensorFile.name} x,y,z data is ERROR \n >>> Data is : $line \n"
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("FileUtils", "Exception : $e")
        } finally {
            reader?.close()
        }
        return "${sensorFile.name} data is OK \n"
    }

    private fun isDecimal12Digits(itemList: List<String>): Boolean {
        fun checkDigits(numberString: String): Boolean {
            return numberString.split(".")[1].length == 12
        }
        val lastThree = itemList.takeLast(3)
        return checkDigits(lastThree[0]) && checkDigits(lastThree[1]) && checkDigits(lastThree[2])
    }

    private fun isFormatValid(input: String, format: String = "yyyy-MM-dd HH:mm:ss.SSS"): Boolean {
        if (input.length != format.length) return false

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