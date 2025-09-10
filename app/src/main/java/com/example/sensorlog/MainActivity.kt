package com.example.sensorlog

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.view.WindowManager
import com.example.sensorlog.databinding.ActivityMainBinding
import com.example.sensorlog.util.SensorLogPermissionObserver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    companion object {
        private val TAG = MainActivity::class.java.simpleName
    }

    @Inject
    lateinit var locationPermissionObserver: SensorLogPermissionObserver

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycle.addObserver(locationPermissionObserver)
    }

    override fun onDestroy() {
        lifecycle.removeObserver(locationPermissionObserver)
        super.onDestroy()
    }
}