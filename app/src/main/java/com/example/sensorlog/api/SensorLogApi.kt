package com.example.sensorlog.api

import com.example.sensorlog.model.Login
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.*

interface SensorLogApi {
//    @POST("api/v1.1/devices/list/")
//    suspend fun postLogin(@Body body: RequestBody): Response<Login>

    @POST("auth/token/login/")
    suspend fun postLogin(@Body body: RequestBody): Response<Login>

    @POST("api/v/1.0/app/start/")
    suspend fun postAppStartTime(@Body body: RequestBody): Response<Unit>

    @POST("api/v/1.0/run/start/")
    suspend fun postRunStartInfo(@Body body: RequestBody): Response<Unit>

    @POST("api/v/1.0/run/status/")
    suspend fun postRunStatusInfo(@Body body: RequestBody): Response<Unit>

    @POST("api/v/1.0/run/finish/")
    suspend fun postRunFinishInfo(@Body body: RequestBody): Response<Unit>

    @POST("api/v/1.0/error/")
    suspend fun postErrorInfo(@Body body: RequestBody): Response<Unit>

    @HTTP(method = "DELETE", path="api/v/1.0/run/{run_id}/", hasBody = true)
    suspend fun deleteFileInfo(@Path("run_id") runId: String, @Body body: RequestBody): Response<Unit?>
}