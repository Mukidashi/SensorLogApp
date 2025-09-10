package com.example.sensorlog.util

import android.location.Location
import androidx.lifecycle.LiveData
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.repository.LocationRepository
import javax.inject.Inject

class LocationLiveData @Inject constructor(
    private val locationRepository: LocationRepository
) : LiveData<Location>() {

    private val onLocationListener = object : LocationRepository.OnLocationListener {
        override fun onLocationChanged(location: Location) {
            value = location
        }

        override fun onProviderChanged(isEnable: Boolean) {
        }
    }

    override fun onInactive() {
        super.onInactive()

        stop()
    }

    fun start() {
        locationRepository.start(onLocationListener)
    }

    fun stop() {
        locationRepository.stop()
    }
}