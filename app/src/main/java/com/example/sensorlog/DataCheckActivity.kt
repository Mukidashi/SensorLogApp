package com.example.sensorlog

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.android.camera.utils.FileUtils
import com.example.sensorlog.databinding.ActivityDataCheckBinding
import com.example.sensorlog.databinding.DirectoryInfoViewBinding
import com.example.sensorlog.ui.recorder.ProgressDismissDialog
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

@AndroidEntryPoint
class DataCheckActivity : AppCompatActivity() {
    companion object {
        private val TAG = DataCheckActivity::class.java.simpleName
        fun createIntent(context: Context): Intent {
            return Intent(
                context,
                DataCheckActivity::class.java
            )
        }
    }

    private val dataCheckViewModel: DataCheckViewModel by viewModels()

    private lateinit var binding: ActivityDataCheckBinding

    @Inject
    lateinit var progressDismissDialog: ProgressDismissDialog

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityDataCheckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        dataCheckViewModel.isChecking.observe(this) { isChecking ->
            if(isChecking) {
                progressDismissDialog.startCheckingDialog()
            } else {
                progressDismissDialog.dismissDialog()
            }
        }

        dataCheckViewModel.timeStampCheckResult.observe(this) { result ->
            result?.let {
                binding.checkResultTextView.text = it
            }
        }

        binding.recyclerView.let {
            it.layoutManager = LinearLayoutManager(this@DataCheckActivity)
            it.adapter = DirectoryListAdapter(this@DataCheckActivity).apply {
                dataCheckViewModel.directoryList.observe(this@DataCheckActivity) { data ->
                    data?.let {
                        submitList(data)
                        binding.progressBar.visibility = View.GONE
                    }
                }
                onItemClickListener = object : DirectoryListAdapter.OnItemClickListener {
                    override fun itemCheckClick(file: File) {
                        binding.checkResultTextView.text = ""
                        dataCheckViewModel.checkDataFile(file)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        dataCheckViewModel.doRefreshDirectoryList()
        if (FileUtils.getDirectoryList().isEmpty()) {
            binding.progressBar.visibility = View.GONE
        }
    }

    private class DirectoryListAdapter constructor(
        private val lifecycleOwner: LifecycleOwner,
    ) : ListAdapter<File, RecyclerView.ViewHolder>(object : DiffUtil.ItemCallback<File>() {
        override fun areItemsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.path == newItem.path
        }

        override fun areContentsTheSame(oldItem: File, newItem: File): Boolean {
            return oldItem.path == newItem.path
        }
    }) {

        class FileInfoViewHolder(val binding: DirectoryInfoViewBinding) :
            RecyclerView.ViewHolder(binding.root) {
            fun bind(item: File, viewLifecycleOwner: LifecycleOwner) {
                binding.run {
                    lifecycleOwner = viewLifecycleOwner
                    fileInfo = item
                    executePendingBindings()
                }
            }
        }

        lateinit var onItemClickListener: OnItemClickListener

        interface OnItemClickListener {
            fun itemCheckClick(file: File)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val layoutInflater = LayoutInflater.from(parent.context)
            return FileInfoViewHolder(DirectoryInfoViewBinding.inflate(layoutInflater, parent, false))
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            if (holder is FileInfoViewHolder) {
                showFileInfoView(holder, position)
            }
        }

        private fun showFileInfoView(holder: FileInfoViewHolder, position: Int) {
            val item = getItem(position)
            holder.bind(item, lifecycleOwner)
            holder.binding.iconCheck.setOnClickListener {
                onItemClickListener.itemCheckClick(item)
            }
        }
    }
}