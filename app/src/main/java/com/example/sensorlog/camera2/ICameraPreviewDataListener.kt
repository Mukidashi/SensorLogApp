package com.example.sensorlog.camera2

interface ICameraPreviewDataListener {
    fun previewNV12DataListener(data: ByteArray)
}