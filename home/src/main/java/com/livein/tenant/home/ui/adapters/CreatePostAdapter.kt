package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.LocalMedia
import com.livein.tenant.home.data.model.MediaType

class MediaPreviewAdapter(
    private val onRemoveClick: (Int) -> Unit
) : ListAdapter<LocalMedia, MediaPreviewAdapter.MediaViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_preview, parent, false)
        return MediaViewHolder(view, onRemoveClick)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }

    class MediaViewHolder(
        itemView: View,
        private val onRemoveClick: (Int) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val imageView: ImageView = itemView.findViewById(R.id.ivPreview)
        private val videoIcon: ImageView = itemView.findViewById(R.id.ivVideoIcon)
        private val fabRemove: FloatingActionButton = itemView.findViewById(R.id.fabRemove)

        fun bind(media: LocalMedia, position: Int) {
            if (media.type == MediaType.IMAGE) {
                videoIcon.visibility = View.GONE

                Glide.with(itemView.context)
                    .load(media.uri)
                    .centerCrop()
                    .into(imageView)

            } else {
                videoIcon.visibility = View.VISIBLE

                Glide.with(itemView.context)
                    .load(media.uri)
                    .centerCrop()
                    .into(imageView)
            }

            fabRemove.setOnClickListener {
                if (bindingAdapterPosition != RecyclerView.NO_POSITION) {
                    onRemoveClick(bindingAdapterPosition)
                }
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<LocalMedia>() {
            override fun areItemsTheSame(oldItem: LocalMedia, newItem: LocalMedia): Boolean {
                return oldItem.uri == newItem.uri
            }

            override fun areContentsTheSame(oldItem: LocalMedia, newItem: LocalMedia): Boolean {
                return oldItem == newItem
            }
        }
    }
}