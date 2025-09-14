package com.example.sensorlog.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.RequestBody
import retrofit2.Response
import com.example.sensorlog.api.SensorLogApi
import com.example.sensorlog.model.Login

@Module
@InstallIn(SingletonComponent::class)
object OfflineApiModule {

    @Provides @Singleton
    fun provideSensorLogApi(): SensorLogApi = object : SensorLogApi {

        override suspend fun postLogin(body: RequestBody): Response<Login> {
            val dummy = Login(
                auth_token = "offline-token"
            )
            return Response.success(dummy)
        }

        override suspend fun postAppStartTime(body: RequestBody): Response<Unit> =
            Response.success(Unit)

        override suspend fun postRunStartInfo(body: RequestBody): Response<Unit> =
            Response.success(Unit)

        override suspend fun postRunStatusInfo(body: RequestBody): Response<Unit> =
            Response.success(Unit)

        override suspend fun postRunFinishInfo(body: RequestBody): Response<Unit> =
            Response.success(Unit)

        override suspend fun postErrorInfo(body: RequestBody): Response<Unit> =
            Response.success(Unit)

        override suspend fun deleteFileInfo(runId: String, body: RequestBody): Response<Unit?> =
            Response.success(null)
    }
}