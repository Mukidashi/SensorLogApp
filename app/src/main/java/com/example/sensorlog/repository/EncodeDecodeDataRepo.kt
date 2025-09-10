package com.example.sensorlog.repository

import com.example.sensorlog.codec.IEncoderDataListener
import com.example.sensorlog.camera2.ICameraPreviewDataListener
import java.util.concurrent.LinkedBlockingQueue
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncodeDecodeDataRepo @Inject constructor() : ICameraPreviewDataListener,
    IEncoderDataListener {

    private var cameraPreviewBuffer = LinkedBlockingQueue<ByteArray>(25)
    private var codecEncodeBuffer = LinkedBlockingQueue<ByteArray>(25)

    fun getCameraPreviewData() : ByteArray {
        return cameraPreviewBuffer.take()
    }

    fun getCodecEncodeData() : ByteArray {
        return codecEncodeBuffer.take()
    }

    override fun previewNV12DataListener(data: ByteArray) {
        cameraPreviewBuffer.offer(data)
    }

    override fun h264EncodeDataListener(data: ByteArray) {
        codecEncodeBuffer.put(data)
    }
}