package com.example.sensorlog

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.util.Log
import android.view.*
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.content.res.AppCompatResources
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.example.android.camera.utils.ButtonClickUtils
import com.example.android.camera.utils.FileUtils
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.example.sensorlog.databinding.ActivityRecordAndCheckBinding
import com.example.sensorlog.ui.recordcheck.VideoCheckFragmentDirections
import com.example.sensorlog.ui.recorder.VideoRecordFragmentDirections
import com.example.sensorlog.util.SensorLogPermissionObserver
import com.example.sensorlog.util.ScreenOrientationHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class VideoRecordAndCheckActivity : AppCompatActivity(), View.OnClickListener {
    companion object {
        private val TAG = VideoRecordAndCheckActivity::class.java.simpleName
        @Volatile
        var screenOrientation: Int = ScreenOrientationHelper.ORIENTATION_TYPE_90
        fun createIntent(context: Context): Intent {
            return Intent(
                context,
                VideoRecordAndCheckActivity::class.java
            )
        }
    }

    @Inject
    lateinit var locationPermissionObserver: SensorLogPermissionObserver

    private val videoRecAndCheckViewModel: VideoRecAndCheckViewModel by viewModels()

    private lateinit var navHostFragment: NavHostFragment

    private lateinit var binding: ActivityRecordAndCheckBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportRequestWindowFeature(Window.FEATURE_NO_TITLE)
        binding = ActivityRecordAndCheckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ScreenOrientationHelper.init(this, object :
            ScreenOrientationHelper.ScreenOrientationChangeListener {
            override fun onChange(orientation: Int) {
                when(orientation) {
                    ScreenOrientationHelper.ORIENTATION_TYPE_0 -> {
                        Log.e(TAG, "ScreenOrientationHelper.ORIENTATION_TYPE_0")
                    }
                    ScreenOrientationHelper.ORIENTATION_TYPE_90 -> {
                        Log.e(TAG, "ScreenOrientationHelper.ORIENTATION_TYPE_90")
                        screenOrientation = ScreenOrientationHelper.ORIENTATION_TYPE_90
                    }
                    ScreenOrientationHelper.ORIENTATION_TYPE_180 -> {
                        Log.e(TAG, "ScreenOrientationHelper.ORIENTATION_TYPE_180")
                    }
                    ScreenOrientationHelper.ORIENTATION_TYPE_270 -> {
                        Log.e(TAG, "ScreenOrientationHelper.ORIENTATION_TYPE_270")
                        screenOrientation = ScreenOrientationHelper.ORIENTATION_TYPE_270
                    }
                }
            }
        })

        navHostFragment =
            supportFragmentManager.findFragmentById(R.id.videoRecordAndCheckNavHostFragment) as NavHostFragment

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lifecycle.addObserver(locationPermissionObserver)

        binding.videoRecordBtn.setOnClickListener(this)
        binding.videoCheckBtn.setOnClickListener(this)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        XXPermissions.with(this)
            .permission(Permission.MANAGE_EXTERNAL_STORAGE)
            .request(object : OnPermissionCallback {
                override fun onGranted(permissions: MutableList<String>, allGranted: Boolean) {
                    Log.d(TAG, "get MANAGE_EXTERNAL_STORAGE　permission success")
                    FileUtils.getSdcardFileDir()
                }
                override fun onDenied(permissions: MutableList<String>, doNotAskAgain: Boolean) {
                    if (doNotAskAgain) {
                        Log.d(TAG, "MANAGE_EXTERNAL_STORAGE permission reject forever")
                        XXPermissions.startPermissionActivity(this@VideoRecordAndCheckActivity, permissions)
                    } else {
                        Log.d(TAG, "get MANAGE_EXTERNAL_STORAGE permission failed")
                    }
                }
            })
    }

    override fun onPause() {
        super.onPause()
        Log.e(TAG, "VideoRecordAndCheckActivity onPause()")
    }

    override fun onResume() {
        super.onResume()
        Log.e(TAG, "VideoRecordAndCheckActivity onResume()")
    }

    override fun onDestroy() {
        lifecycle.removeObserver(locationPermissionObserver)
        ScreenOrientationHelper.unRegister()
        super.onDestroy()
    }

    override fun onClick(v: View?) {
        when (v?.id) {
            R.id.videoRecordBtn -> {
                if (!ButtonClickUtils.isFastClick()) {
                    showVideoRecordUI()
                }
            }
            R.id.videoCheckBtn -> {
                if (!ButtonClickUtils.isFastClick()) {
                    showVideoCheckUI()
                }
            }
        }
    }

    private fun toggleNavBtn(isNavToRecord: Boolean) {
        val recordBtnColor = if (isNavToRecord) R.color.navBtnSelected else R.color.navBtnUnselected
        val checkBtnColor = if (isNavToRecord) R.color.navBtnUnselected else R.color.navBtnSelected

        val recordImg = if (isNavToRecord) AppCompatResources.getDrawable(
            applicationContext,
            R.mipmap.record_selected
        ) else AppCompatResources.getDrawable(applicationContext, R.mipmap.record_unselected)
        recordImg?.setBounds(0, 0, recordImg.minimumWidth, recordImg.minimumHeight)

        val checkImg = if (isNavToRecord) AppCompatResources.getDrawable(
            applicationContext,
            R.mipmap.check_unselected
        ) else AppCompatResources.getDrawable(applicationContext, R.mipmap.check_selected)
        checkImg?.setBounds(0, 0, checkImg.minimumWidth, checkImg.minimumHeight)

        binding.videoRecordBtn.setTextColor(getColor(recordBtnColor))
        binding.videoRecordBtn.setCompoundDrawables(null, recordImg, null, null)

        binding.videoCheckBtn.setTextColor(getColor(checkBtnColor))
        binding.videoCheckBtn.setCompoundDrawables(null, checkImg, null, null)
    }

    private fun showVideoRecordUI() {
        if (navHostFragment.navController.currentDestination?.id == R.id.videoRecordFragment) return

        toggleNavBtn(true)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        val navOptions: NavOptions = NavOptions.Builder()
            .setPopUpTo(R.id.videoRecordFragment, true)
            .setLaunchSingleTop(true)
            .setEnterAnim(R.anim.card_flip_left_in)
            .setExitAnim(R.anim.card_flip_left_out)
            .setPopEnterAnim(R.anim.card_flip_left_in)
            .setPopExitAnim(R.anim.card_flip_left_out)
            .build()
        navHostFragment.navController
            .navigate(
                VideoCheckFragmentDirections.actionVideoCheckFragmentToVideoRecordFragment(),
                navOptions
            )
    }

    fun showVideoCheckUI() {
        if (navHostFragment.navController.currentDestination?.id == R.id.videoCheckFragment) return
        if (videoRecAndCheckViewModel.isRecording.value == true) {
            toast("撮影中です")
            return
        }

        toggleNavBtn(false)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR

        val navOptions: NavOptions = NavOptions.Builder()
            .setPopUpTo(R.id.videoCheckFragment, true)
            .setLaunchSingleTop(true)
            .setEnterAnim(R.anim.card_flip_right_in)
            .setExitAnim(R.anim.card_flip_right_out)
            .setPopEnterAnim(R.anim.card_flip_right_in)
            .setPopExitAnim(R.anim.card_flip_right_out)
            .build()
        navHostFragment.navController
            .navigate(
                VideoRecordFragmentDirections.actionVideoRecordFragmentToVideoCheckFragment(),
                navOptions
            )
    }

    private fun toast(content: String) {
        Toast.makeText(applicationContext, content, Toast.LENGTH_SHORT).show()
    }

    override fun onBackPressed() {
        AlertDialog.Builder(this).setTitle("アプリを終了しますか？")
            .setPositiveButton("はい") { _, _ -> finish() }
            .setNegativeButton("いいえ") { dialog, _ -> dialog.dismiss() }.show()
    }
}