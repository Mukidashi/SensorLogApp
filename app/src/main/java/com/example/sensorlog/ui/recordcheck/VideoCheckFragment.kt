package com.example.sensorlog.ui.recordcheck

import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.android.camera.utils.FileUtils
import com.example.sensorlog.*
import com.example.sensorlog.databinding.DialogDeleteFileBinding
import com.example.sensorlog.databinding.FragmentVideoCheckBinding
import com.example.sensorlog.model.Future
import com.example.sensorlog.model.LoginUserInfo
import com.example.sensorlog.model.Mp4FileMetadata
import com.example.sensorlog.ui.BaseFragment
import com.example.sensorlog.ui.adapter.FileListAdapter
import com.example.sensorlog.ui.login.LoginViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class VideoCheckFragment :
    BaseFragment<FragmentVideoCheckBinding>(FragmentVideoCheckBinding::inflate) {

    @Inject
    lateinit var adapter: FileListAdapter

    private val DELETE_FILE_PREFIX = "delete_history_"

    private val recordFileListViewModel: VideoRecAndCheckViewModel by activityViewModels()
    private val loginViewModel: LoginViewModel by viewModels()
    private lateinit var deleteFileName: String
    private lateinit var deleteFilePath: String
    private lateinit var dialogDeleteFileBinding: DialogDeleteFileBinding
    private lateinit var deleteDialog: AlertDialog

    override fun setUpViewsAndObserve(view: View) {
        super.setUpViewsAndObserve(view)

        adapter.run {
            onItemClickListener = object : FileListAdapter.OnItemClickListener {
                override fun itemClick(fileMetadata: Mp4FileMetadata) {
                    gotoVideoPlayerActivity(fileMetadata)
                }

                override fun itemDeleteClick(fileMetadata: Mp4FileMetadata) {
                    deleteAllFiles(fileMetadata)
                }

                private fun gotoVideoPlayerActivity(fileMetadata: Mp4FileMetadata) {
                    val intent = VideoMediaPlayActivity.createIntent(requireContext())
                    intent.putExtras(Bundle().apply {
                        putString(VideoMediaPlayActivity.filePathKey, fileMetadata.path)
                        putString(VideoMediaPlayActivity.fileNameKey, fileMetadata.name)
                    })
                    startActivity(intent)
                }

                private fun deleteAllFiles(fileMetadata: Mp4FileMetadata) {
                    dialogDeleteFileBinding =
                        DialogDeleteFileBinding.inflate(layoutInflater).apply {
                            dialogDeleteTitleText.text = getString(
                                R.string.dialog_delete_title_text,
                                fileMetadata.name.split(".")[0]
                            )
                        }
                    deleteDialog = AlertDialog.Builder(requireContext())
                        .setView(dialogDeleteFileBinding.root)
                        .setCancelable(false)
                        .setPositiveButton("OK", null)
                        .setNegativeButton(getString(R.string.dialog_delete_button_cancel)) { dialog, _ ->
                            dialog.dismiss()
                        }.create()
                    deleteDialog.show()
                    deleteDialog.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                        setOnClickListener {
                            isEnabled = false
                            val passWord =
                                dialogDeleteFileBinding.dialogDeleteInputEdit.text.toString()
                            loginViewModel.login(LoginUserInfo.username, passWord)
                            deleteFileName = fileMetadata.name
                            deleteFilePath = fileMetadata.path
                        }
                    }
                }
            }
            recordFileListViewModel.recordFileList.observe(viewLifecycleOwner) {
                it?.let {
                    submitList(it)
                    binding.progressBar.visibility = View.GONE
                }
            }
        }

        binding.recyclerView.let {
            it.layoutManager = LinearLayoutManager(requireContext())
            it.adapter = adapter
        }

        binding.userIDTextView.text = "ユーザID: " + LoginUserInfo.username
        binding.appVersion.text = "バージョン: " + BuildConfig.VERSION_NAME

        recordFileListViewModel.freeSpace.observe(viewLifecycleOwner) {
            binding.freeSpaceTextView.text = getString(R.string.sd_free).format(it)
            val recordAvailableTime =
                if (it - 1.0f > 0) (it - 1.0f).times(1024).div(3.5).div(60).toInt() else 0
            binding.titleInfoTextView.text =
                getString(R.string.record_available_time).format(recordAvailableTime)
        }
        recordFileListViewModel.totalSpace.observe(viewLifecycleOwner) {
            binding.totalSpaceTextView.text = getString(R.string.sd_total).format(it)
        }

        loginViewModel.userInfo.observe(viewLifecycleOwner) {
            when (it) {
                is Future.Proceeding -> {
                    Log.e(TAG, "app login is proceeding")
                }
                is Future.Success -> {
                    Log.d(TAG, "app login Success value is ${it.value}")
                    deleteDialog.dismiss()
                    val (folderName, isDeleted) = FileUtils.deleteFolder(deleteFilePath)
                    if (isDeleted) {
                        recordFileListViewModel.doRefreshRecordFileList(FileUtils.getSdcardFileDir())
                        AlertDialog.Builder(requireContext())
                            .setTitle(
                                getString(
                                    R.string.dialog_delete_done,
                                    deleteFileName.split(".")[0]
                                )
                            )
                            .setPositiveButton("OK") { dialog, _ ->
                                dialog.dismiss()
                            }.create().show()
                        folderName?.let { f ->
                            recordFileListViewModel.deleteFileInfo(f.split("_")[1])
                            recordFileListViewModel.recordDeleteFileInfo("$DELETE_FILE_PREFIX${LoginUserInfo.username}.txt", folderName)
                        }
                    } else {
                        toast("Delete failed, the files maybe has been deleted already")
                    }
                }
                is Future.Error -> {
                    Log.d(TAG, "app login is ERROR: ${it.error}")
                    dialogDeleteFileBinding.dialogDeleteErrorPwdTip.visibility = View.VISIBLE
                    deleteDialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled = true
                }
            }
        }

        if(BuildConfig.DEBUG) {
            binding.dataCheckBtn.apply {
                visibility = View.VISIBLE
                setOnClickListener {
                    val intent = DataCheckActivity.createIntent(requireContext())
                    startActivity(intent)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        recordFileListViewModel.doRefreshRecordFileList(FileUtils.getSdcardFileDir())
        if (recordFileListViewModel.getRecordFileList(FileUtils.getSdcardFileDir()).isEmpty()) {
            binding.progressBar.visibility = View.GONE
        }
    }

}