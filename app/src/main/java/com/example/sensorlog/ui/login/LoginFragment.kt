package com.example.sensorlog.ui.login

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.chibatching.kotpref.bulk
import com.example.sensorlog.BuildConfig
import com.example.sensorlog.VideoRecordAndCheckActivity
import com.example.sensorlog.databinding.FragmentLoginMaterialBinding
import com.example.sensorlog.model.Future
import com.example.sensorlog.model.Login
import com.example.sensorlog.model.LoginUserInfo
import com.example.sensorlog.util.PermissionListener
import com.example.sensorlog.util.RoadmanagerRoadSurfaceConditionSurveyPermissionObserver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class LoginFragment : Fragment() {
    companion object {
        private val TAG = LoginFragment::class.java.simpleName
        var userID = 0
    }

    @Inject
    lateinit var locationPermissionObserver: RoadmanagerRoadSurfaceConditionSurveyPermissionObserver

    private val viewModel: LoginViewModel by viewModels()
    private var _binding: FragmentLoginMaterialBinding? = null
    private val binding get() = _binding!!

    lateinit var user: Login

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (LoginUserInfo.token != "") {
            goToRecordFragment()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginMaterialBinding.inflate(layoutInflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.loginButton.setOnClickListener { tapLoginButton() }
        binding.appVersionText.text = "v" + BuildConfig.VERSION_NAME

        viewModel.run {
            userInfo.observe(viewLifecycleOwner) {
                when (it) {
                    is Future.Proceeding -> {
                        binding.progressIndicator.show()
                    }
                    is Future.Success -> {
                        binding.progressIndicator.hide()
                        user = it.value
                        Log.d("kokoha", user.auth_token)
                        LoginUserInfo.bulk {
                            token = user.auth_token
                            username = binding.username.text.toString()
                            password = binding.password.text.toString()
                        }
                        goToRecordFragment()
                    }
                    is Future.Error -> {
                        binding.progressIndicator.hide()
                        Toast.makeText(requireContext(), "ユーザ名もしくはパスワードが違います", Toast.LENGTH_LONG)
                            .show()
                    }
                }
            }

            appStartInfo.observe(viewLifecycleOwner) {
                when (it) {
                    is Future.Proceeding -> {
                        Log.e(TAG, "appStartInfo post is proceeding")
                    }
                    is Future.Success -> {
                        Log.e(TAG, "Future.Success value is ${it.value}")
                        startActivity(VideoRecordAndCheckActivity.createIntent(requireContext()))
                        requireActivity().finish()
                    }
                    is Future.Error -> {
                        Toast.makeText(requireContext(), "api/v/1.0/app/start API Error!!", Toast.LENGTH_LONG)
                            .show()
                    }
                }
            }
        }

        locationPermissionObserver.permissionListener = object : PermissionListener {
            override fun permissionGranted() {
            }

            override fun permissionDenied() {
            }
        }
    }

    override fun onResume() {
        super.onResume()
        binding.progressIndicator.hide()
        if (!locationPermissionObserver.checkPermission()) {
            locationPermissionObserver.launch()
        }
    }

    override fun onDestroy() {
        _binding = null
        super.onDestroy()
    }

    private fun tapLoginButton() {
        viewModel.login(binding.username.text.toString(), binding.password.text.toString())
    }

    private fun goToRecordFragment() {
        viewModel.postAppStartTime()
    }
}