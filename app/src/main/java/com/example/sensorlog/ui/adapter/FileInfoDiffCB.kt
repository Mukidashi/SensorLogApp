package com.example.sensorlog.ui.adapter

import androidx.recyclerview.widget.DiffUtil
import com.example.sensorlog.model.Mp4FileMetadata

class FileInfoDiffCB : DiffUtil.ItemCallback<Mp4FileMetadata>() {
    override fun areItemsTheSame(oldItem: Mp4FileMetadata, newItem: Mp4FileMetadata): Boolean {
        return oldItem.path == newItem.path
    }

    override fun areContentsTheSame(oldItem: Mp4FileMetadata, newItem: Mp4FileMetadata): Boolean {
        return oldItem.path == newItem.path
    }
}
