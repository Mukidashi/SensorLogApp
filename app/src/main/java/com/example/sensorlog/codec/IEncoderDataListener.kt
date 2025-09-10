package com.example.sensorlog.codec

interface IEncoderDataListener {
    fun h264EncodeDataListener(data: ByteArray)
}