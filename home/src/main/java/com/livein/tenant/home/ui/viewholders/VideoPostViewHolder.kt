package com.livein.tenant.home.ui.viewholders

import android.view.View
import android.view.ViewGroup
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.home.data.model.MediaItem as PostMediaItem

/**
 * ViewHolder for video posts with ExoPlayer integration
 * Handles video playback, auto-play, and cleanup
 */
class VideoPostViewHolder(
    itemView: View,
    private val playerView: PlayerView
) : RecyclerView.ViewHolder(itemView) {

    private var exoPlayer: ExoPlayer? = null
    private var currentMediaUrl: String? = null
    private var isPlaying = false

    /**
     * Bind video media to the player
     */
    fun bind(media: PostMediaItem, shouldAutoPlay: Boolean = false) {
        val videoUrl = if (media.type == "video") media.url else null
        if (videoUrl == null) {
            playerView.visibility = View.GONE
            releasePlayer()
            return
        }

        playerView.visibility = View.VISIBLE

        // If same video, don't recreate player
        if (currentMediaUrl == videoUrl && exoPlayer != null) {
            if (shouldAutoPlay && !isPlaying) {
                exoPlayer?.play()
                isPlaying = true
            }
            return
        }

        // Release previous player
        releasePlayer()

        // Create new player
        exoPlayer = ExoPlayer.Builder(itemView.context).build().apply {
            val mediaItem = MediaItem.fromUri(videoUrl)
            setMediaItem(mediaItem)
            prepare()
            
            if (shouldAutoPlay) {
                play()
                this@VideoPostViewHolder.isPlaying = true
            } else {
                pause()
                this@VideoPostViewHolder.isPlaying = false
            }

            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_ENDED -> {
                            seekTo(0)
                            pause()
                            this@VideoPostViewHolder.isPlaying = false
                        }
                        Player.STATE_READY -> {
                            // Video is ready to play
                        }
                        Player.STATE_BUFFERING -> {
                            // Video is buffering
                        }
                        Player.STATE_IDLE -> {
                            // Player is idle
                        }
                    }
                }
                
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    // Handle playback errors
                    pause()
                    this@VideoPostViewHolder.isPlaying = false
                }
            })
        }

        // Configure PlayerView
        playerView.player = exoPlayer
        playerView.useController = true
        playerView.controllerShowTimeoutMs = 3000
        playerView.controllerAutoShow = true
        
        // Set thumbnail if available
        if (media.thumbnailUrl.isNotEmpty()) {
            // Thumbnail will be shown by ExoPlayer automatically if set in MediaItem
            // For now, we rely on ExoPlayer's default thumbnail handling
        }
        
        currentMediaUrl = videoUrl
    }

    /**
     * Pause video playback
     */
    fun pause() {
        exoPlayer?.pause()
        isPlaying = false
    }

    /**
     * Resume video playback
     */
    fun play() {
        exoPlayer?.play()
        isPlaying = true
    }

    /**
     * Release ExoPlayer resources
     */
    fun releasePlayer() {
        exoPlayer?.release()
        exoPlayer = null
        currentMediaUrl = null
        isPlaying = false
        playerView.player = null
    }

    /**
     * Check if video should auto-play based on visibility
     */
    fun checkAutoPlay(visiblePercent: Float) {
        if (visiblePercent >= 0.7f && !isPlaying && exoPlayer != null) {
            play()
        } else if (visiblePercent < 0.7f && isPlaying) {
            pause()
        }
    }
}

