package com.example.sensorlog.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.sensorlog.databinding.FileInfoViewBinding
import com.example.sensorlog.model.Mp4FileMetadata
import javax.inject.Inject

class FileListAdapter @Inject constructor(
    private val fragment: Fragment,
) : ListAdapter<Mp4FileMetadata, RecyclerView.ViewHolder>(FileInfoDiffCB()) {

    class FileInfoViewHolder(val binding: FileInfoViewBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: Mp4FileMetadata, viewLifecycleOwner: LifecycleOwner) {
            binding.run {
                lifecycleOwner = viewLifecycleOwner
                fileInfo = item
                executePendingBindings()
            }
        }
    }

    lateinit var onItemClickListener: OnItemClickListener

    interface OnItemClickListener {
        fun itemClick(fileMetadata: Mp4FileMetadata)
        fun itemDeleteClick(fileMetadata: Mp4FileMetadata)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val layoutInflater = LayoutInflater.from(parent.context)
        return FileInfoViewHolder(FileInfoViewBinding.inflate(layoutInflater, parent, false))
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is FileInfoViewHolder) {
            showFileInfoView(holder, position)
        }
    }

    private fun showFileInfoView(holder: FileInfoViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item, fragment.viewLifecycleOwner)
        holder.itemView.setOnClickListener {
            onItemClickListener.itemClick(item)
        }
        holder.binding.iconDelete.setOnClickListener {
            onItemClickListener.itemDeleteClick(item)
        }
    }
}
