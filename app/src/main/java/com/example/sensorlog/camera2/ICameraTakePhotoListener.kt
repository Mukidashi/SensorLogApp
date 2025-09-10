package com.example.sensorlog.camera2

interface ICameraTakePhotoListener {
    fun takePhotoDataListener(orientation: Int, data: ByteArray)
}