package com.example.sensorlog.model

import com.chibatching.kotpref.KotprefModel

object LoginUserInfo: KotprefModel() {
    var token by stringPref()
    var password by stringPref()
    var username by stringPref()
}