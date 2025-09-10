package com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.archive

import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.view.Window
import android.view.WindowManager
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.databinding.ActivityHomeBinding
import com.urbanxtech.roadmanagerroadsurfaceconditionsurvey.util.RoadmanagerRoadSurfaceConditionSurveyPermissionObserver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {
    companion object {
        private val TAG = HomeActivity::class.java.simpleName
        fun createIntent(context: Context): Intent {
            return Intent(
                context,
                HomeActivity::class.java
            ).apply {
                flags = (Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    @Inject
    lateinit var locationPermissionObserver: RoadmanagerRoadSurfaceConditionSurveyPermissionObserver

    private lateinit var binding: ActivityHomeBinding

//    private val homeViewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycle.addObserver(locationPermissionObserver)
    }

    override fun onDestroy() {
        lifecycle.removeObserver(locationPermissionObserver)
        super.onDestroy()
    }
}