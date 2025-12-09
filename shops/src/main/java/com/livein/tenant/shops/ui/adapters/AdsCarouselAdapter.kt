package com.livein.tenant.shops.ui.adapters

import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.AdData
import com.livein.tenant.shops.databinding.ItemAdImageBinding
import com.livein.tenant.shops.databinding.ItemAdVideoBinding
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class AdsCarouselAdapter(
    private val onAdClick: (AdData) -> Unit
) : ListAdapter<AdData, RecyclerView.ViewHolder>(AdDiffCallback()) {

    companion object {
        private const val VIEW_TYPE_IMAGE = 1
        private const val VIEW_TYPE_VIDEO = 2
    }

    override fun getItemViewType(position: Int): Int {
        val ad = getItem(position)
        val effectiveMediaType = ad.getEffectiveMediaType()
        return when (effectiveMediaType.lowercase()) {
            AdData.MEDIA_TYPE_IMAGE.lowercase() -> VIEW_TYPE_IMAGE
            AdData.MEDIA_TYPE_VIDEO.lowercase() -> VIEW_TYPE_VIDEO
            else -> VIEW_TYPE_IMAGE // Default to image if unknown
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_TYPE_IMAGE -> {
                val binding = ItemAdImageBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                ImageAdViewHolder(binding, onAdClick)
            }
            VIEW_TYPE_VIDEO -> {
                val binding = ItemAdVideoBinding.inflate(
                    LayoutInflater.from(parent.context),
                    parent,
                    false
                )
                VideoAdViewHolder(binding, onAdClick)
            }
            else -> throw IllegalArgumentException("Unknown view type: $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val ad = getItem(position)
        when (holder) {
            is ImageAdViewHolder -> holder.bind(ad)
            is VideoAdViewHolder -> holder.bind(ad)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is VideoAdViewHolder) {
            holder.releasePlayer()
        }
    }

    class ImageAdViewHolder(
        private val binding: ItemAdImageBinding,
        private val onAdClick: (AdData) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(ad: AdData) {
            // Load image using Glide
            Glide.with(binding.root.context)
                .load(ad.imageUrl)
                .centerCrop()
                .into(binding.imageViewAd)

            // Handle click
            binding.clickOverlay.setOnClickListener {
                if (!ad.redirectUrl.isNullOrBlank()) {
                    onAdClick(ad)
                }
            }
        }
    }

    class VideoAdViewHolder(
        private val binding: ItemAdVideoBinding,
        private val onAdClick: (AdData) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var player: ExoPlayer? = null
        private var currentAd: AdData? = null

        fun bind(ad: AdData) {
            currentAd = ad

            // Release previous player if exists
            releasePlayer()

            // Create and setup ExoPlayer
            val context = binding.root.context
            player = ExoPlayer.Builder(context).build().apply {
                val mediaItem = MediaItem.fromUri(Uri.parse(ad.videoUrl ?: ""))
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true // Auto-play when visible
                volume = 0f // Mute by default
                repeatMode = Player.REPEAT_MODE_ONE // Loop the video
            }

            binding.playerView.player = player

            // Handle click
            binding.clickOverlay.setOnClickListener {
                if (!ad.redirectUrl.isNullOrBlank()) {
                    onAdClick(ad)
                }
            }
        }

        fun releasePlayer() {
            player?.let {
                it.stop()
                it.release()
                player = null
            }
            binding.playerView.player = null
        }
    }

    private class AdDiffCallback : DiffUtil.ItemCallback<AdData>() {
        override fun areItemsTheSame(oldItem: AdData, newItem: AdData): Boolean {
            // Use a combination of title and mediaType as unique identifier
            return oldItem.title == newItem.title && oldItem.mediaType == newItem.mediaType
        }

        override fun areContentsTheSame(oldItem: AdData, newItem: AdData): Boolean {
            return oldItem == newItem
        }
    }
}

