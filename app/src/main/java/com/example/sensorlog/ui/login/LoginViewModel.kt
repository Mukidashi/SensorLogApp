package com.example.sensorlog.ui.login

import androidx.lifecycle.*
import com.example.sensorlog.model.Future
import com.example.sensorlog.model.Login
import com.example.sensorlog.repository.SensorLogApiRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import okhttp3.MultipartBody
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(private val sensorlogApiRepository: SensorLogApiRepository) :
    ViewModel() {

    private val _userInfo = MutableLiveData<Future<Login>>(Future.Proceeding)
    val userInfo: LiveData<Future<Login>> = _userInfo

    private val _appStartInfo = MutableLiveData<Future<Unit>>(Future.Proceeding)
    val appStartInfo: LiveData<Future<Unit>> = _appStartInfo


    fun login(userName: String, password: String) = viewModelScope.launch {
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("username", userName)
            .addFormDataPart("password", password)
            .build()
        sensorlogApiRepository.login(requestBody).onEach { _userInfo.value = it }
            .collect()
    }

    fun postAppStartTime() = viewModelScope.launch {
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("timestamp", getTimestamp())
            .build()
        sensorlogApiRepository.postAppStartTime(requestBody).onEach {
            _appStartInfo.value = it
        }.collect()
    }

    private fun getTimestamp(formatPattern: String = "yyyy-MM-dd HH:mm:ss.SSS"): String {
        return SimpleDateFormat(
            formatPattern, Locale.JAPAN
        ).format(System.currentTimeMillis())
    }
}