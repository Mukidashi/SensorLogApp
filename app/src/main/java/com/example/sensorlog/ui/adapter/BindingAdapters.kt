package com.example.sensorlog.ui.adapter

import android.graphics.Bitmap
import android.widget.ImageView
import androidx.databinding.BindingAdapter
import coil.load

object BindingAdapters {
    @BindingAdapter("bitmap")
    @JvmStatic
    fun loadBitMap(view: ImageView, bitmap: Bitmap?){
        bitmap?.let {
            view.load(it)
        }
    }
}