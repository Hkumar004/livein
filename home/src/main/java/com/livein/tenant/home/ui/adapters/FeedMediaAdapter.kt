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

    private var onMediaClickListener: ((Int) -> Unit)? = null

    fun setOnMediaClickListener(listener: (Int) -> Unit) {
        onMediaClickListener = listener
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_preview, parent, false)
        return MediaViewHolder(view, onMediaClickListener)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(getItem(position), position)
    }

    class MediaViewHolder(
        itemView: View,
        private val clickListener: ((Int) -> Unit)?
    ) : RecyclerView.ViewHolder(itemView) {

        private val imageView: ImageView = itemView.findViewById(R.id.ivPreview)
        private val videoIcon: ImageView = itemView.findViewById(R.id.ivVideoIcon)

        init {
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                clickListener?.invoke(position)
            }
        }

        fun bind(media: MediaItem, position: Int) {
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
