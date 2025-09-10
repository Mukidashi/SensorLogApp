package com.example.sensorlog.repository

import com.example.sensorlog.api.SensorLogApi
import com.example.sensorlog.model.*
import com.example.sensorlog.util.apiFlow
import com.example.sensorlog.util.apiNullableFlow
import kotlinx.coroutines.flow.Flow
import okhttp3.RequestBody
import javax.inject.Inject

class SensorLogApiRepository @Inject constructor(private val sensorLogApi: SensorLogApi) {
    fun login(body: RequestBody): Flow<Future<Login>> = apiFlow { sensorLogApi.postLogin(body) }

    fun postAppStartTime(body: RequestBody): Flow<Future<Unit>> = apiFlow { sensorLogApi.postAppStartTime(body) }

    fun postRunStartInfo(body: RequestBody): Flow<Future<Unit>> = apiFlow { sensorLogApi.postRunStartInfo(body) }

    fun postRunStatusInfo(body: RequestBody): Flow<Future<Unit>> = apiFlow { sensorLogApi.postRunStatusInfo(body) }

    fun postRunFinishInfo(body: RequestBody): Flow<Future<Unit>> = apiFlow { sensorLogApi.postRunFinishInfo(body) }

    fun postErrorInfo(body: RequestBody): Flow<Future<Unit>> = apiFlow { sensorLogApi.postErrorInfo(body) }

    fun deleteFileInfo(runId: String, body: RequestBody): Flow<Future<Unit?>> = apiNullableFlow { sensorLogApi.deleteFileInfo(runId, body) }
}