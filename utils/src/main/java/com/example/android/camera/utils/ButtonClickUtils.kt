package com.example.android.camera.utils

object ButtonClickUtils {
    private var lastClickTime: Long = 0
    private const val interval: Long = 1100

    fun isFastClick(): Boolean {
        if (System.currentTimeMillis() - lastClickTime < interval) {
            return true
        }
        lastClickTime = System.currentTimeMillis()
        return false
    }
}