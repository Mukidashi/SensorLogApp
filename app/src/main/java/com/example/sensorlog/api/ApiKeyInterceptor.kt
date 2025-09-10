package com.example.sensorlog.api

import com.example.sensorlog.model.LoginUserInfo
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

class ApiKeyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request: Request = chain.request()
        val url: String = request.url.toString()
        return if(url.contains("auth/token/login/")) {
            chain.proceed(request)
        } else {
            val newRequest = chain.request().newBuilder()
                .header("Authorization", "Token ${LoginUserInfo.token}")
                .build()
            chain.proceed(newRequest)
        }
    }
}