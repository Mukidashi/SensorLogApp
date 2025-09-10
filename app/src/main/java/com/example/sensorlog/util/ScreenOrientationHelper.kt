package com.example.sensorlog.util

import android.content.Context
import android.view.OrientationEventListener
import android.view.Surface

object ScreenOrientationHelper {
    const val ORIENTATION_TYPE_0 = 0
    const val ORIENTATION_TYPE_90 = 90
    const val ORIENTATION_TYPE_180 = 180
    const val ORIENTATION_TYPE_270 = 270
    private var orientationEventListener: OrientationEventListener? = null
    private var screenOrientationChangeListener:
            ScreenOrientationChangeListener? = null
    private var currentType = ORIENTATION_TYPE_0

    fun init(context: Context, listener: ScreenOrientationChangeListener) {
        screenOrientationChangeListener = listener
        orientationEventListener = object :
            OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (screenOrientationChangeListener == null) {
                    return
                }
                if (orientation > 340 || orientation < 20) {
                    //0
                    if (currentType == ORIENTATION_TYPE_0) {
                        return
                    }
                    if (getScreenRotation(context) == Surface.ROTATION_0) {
                        screenOrientationChangeListener!!.onChange(ORIENTATION_TYPE_0)
                        currentType = ORIENTATION_TYPE_0
                    }
                } else if (orientation in 71..109) {
                    //90
                    if (currentType == ORIENTATION_TYPE_90) {
                        return
                    }
                    val angle = getScreenRotation(context)
                    if (angle == Surface.ROTATION_270) {
                        screenOrientationChangeListener!!.onChange(ORIENTATION_TYPE_90)
                        currentType = ORIENTATION_TYPE_90
                    }
                } else if (orientation in 161..199) {
                    //180
                    if (currentType == ORIENTATION_TYPE_180) {
                        return
                    }
                    val angle = getScreenRotation(context)
                    if (angle == Surface.ROTATION_180) {
                        screenOrientationChangeListener!!.onChange(ORIENTATION_TYPE_180)
                        currentType = ORIENTATION_TYPE_180
                    }
                } else if (orientation in 251..289) {
                    //270
                    if (currentType == ORIENTATION_TYPE_270) {
                        return
                    }
                    val angle = getScreenRotation(context)
                    if (angle == Surface.ROTATION_90) {
                        screenOrientationChangeListener!!.onChange(ORIENTATION_TYPE_270)
                        currentType = ORIENTATION_TYPE_270
                    }
                }
            }
        }
        register()
    }

    private fun getScreenRotation(context: Context): Int {
        return context.display?.rotation ?: ORIENTATION_TYPE_0
    }

    private fun register() {
        orientationEventListener?.enable()
    }

    fun unRegister() {
        orientationEventListener?.disable()
    }

    interface ScreenOrientationChangeListener {
        fun onChange(orientation: Int)
    }
}