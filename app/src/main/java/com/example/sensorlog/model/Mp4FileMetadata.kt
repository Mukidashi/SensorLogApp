package com.example.sensorlog.model

import android.graphics.Bitmap

data class Mp4FileMetadata(
    val bitmap: Bitmap?,
    val name: String,
    val path: String,
    val duration: String?,
    val width: String?,
    val height: String?,
    val fps: String?,
    val size: String?,
    val endTime: String?
)