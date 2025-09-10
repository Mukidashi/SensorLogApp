package com.example.sensorlog.util

import androidx.lifecycle.DefaultLifecycleObserver

abstract class AbstractPermissionObserver: DefaultLifecycleObserver {
    var isGranted: Boolean = false
    var permissionListener: PermissionListener? = null

    abstract fun launch()
    abstract fun checkPermission(): Boolean
}