package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.MediaItem

/**
 * Adapter for ViewPager2 to display media in fullscreen
 * ViewPager2 uses RecyclerView.Adapter internally
 */
class MediaViewPagerAdapter(
    private val mediaList: List<MediaItem>
) : RecyclerView.Adapter<MediaViewPagerAdapter.MediaViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_media_fullscreen, parent, false)
        return MediaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(mediaList[position])
    }

    override fun getItemCount() = mediaList.size

    class MediaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val imageView: ImageView = itemView.findViewById(R.id.ivFullscreenMedia)

        fun bind(media: MediaItem) {
            if (media.type == "video") {
                // For videos, show thumbnail
                Glide.with(itemView.context)
                    .load(media.thumbnailUrl.ifEmpty { media.url })
                    .centerCrop()
                    .placeholder(R.drawable.ic_account_circle)
                    .error(R.drawable.ic_account_circle)
                    .into(imageView)
            } else {
                // For images, use centerCrop for Instagram-like display
                Glide.with(itemView.context)
                    .load(media.url)
                    .centerCrop()
                    .placeholder(R.drawable.ic_account_circle)
                    .error(R.drawable.ic_account_circle)
                    .into(imageView)
            }
        }
    }
}
