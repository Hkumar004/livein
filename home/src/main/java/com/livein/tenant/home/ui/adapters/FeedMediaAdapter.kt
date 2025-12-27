package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.MediaItem

class FeedMediaAdapter :
    ListAdapter<MediaItem, FeedMediaAdapter.MediaViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_preview, parent, false)
        return MediaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class MediaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val imageView: ImageView = itemView.findViewById(R.id.ivPreview)
        private val videoIcon: ImageView = itemView.findViewById(R.id.ivVideoIcon)

        fun bind(media: MediaItem) {
            if (media.type == "video") {
                videoIcon.visibility = View.VISIBLE
                Glide.with(itemView.context)
                    .load(media.thumbnailUrl.ifEmpty { media.url })
                    .centerCrop()
                    .into(imageView)
            } else {
                videoIcon.visibility = View.GONE
                Glide.with(itemView.context)
                    .load(media.url)
                    .centerCrop()
                    .into(imageView)
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<MediaItem>() {
            override fun areItemsTheSame(old: MediaItem, new: MediaItem) =
                old.url == new.url

            override fun areContentsTheSame(old: MediaItem, new: MediaItem) =
                old == new
        }
    }
}
