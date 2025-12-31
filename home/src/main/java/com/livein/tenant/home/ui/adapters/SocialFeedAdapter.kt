package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.SocialPost
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Callback interface for post interactions
 */
interface PostInteractionListener {
    fun onLikeClick(postId: String)
    fun onCommentClick(postId: String)
    fun onShareClick(postId: String)
    fun onPostClick(postId: String)
    fun onMediaClick(postId: String, mediaIndex: Int)
}

class SocialFeedAdapter(
    private val interactionListener: PostInteractionListener? = null
) : ListAdapter<SocialPost, SocialFeedAdapter.PostViewHolder>(DiffCallback()) {

    // Map to track like state for each post
    private val likeStates: MutableMap<String, Boolean> = mutableMapOf()

    /**
     * Update like state for a specific post
     */
    fun updateLikeState(postId: String, isLiked: Boolean) {
        likeStates[postId] = isLiked
        // Find and update the specific item
        val position = currentList.indexOfFirst { it.postId == postId }
        if (position >= 0) {
            notifyItemChanged(position)
        }
    }

    /**
     * Update like states for multiple posts
     */
    fun updateLikeStates(states: Map<String, Boolean>) {
        likeStates.putAll(states)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view, interactionListener)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = getItem(position)
        val isLiked = likeStates[post.postId] ?: false
        holder.bind(post, isLiked)
        
        // Add fade-in animation for new items
        holder.itemView.alpha = 0f
        holder.itemView.animate()
            .alpha(1f)
            .setDuration(300)
            .setStartDelay((position * 50).toLong().coerceAtMost(300))
            .start()
    }

    override fun onViewRecycled(holder: PostViewHolder) {
        super.onViewRecycled(holder)
        // Release video player when view is recycled
        holder.releaseVideoPlayer()
    }

    inner class PostViewHolder(
        itemView: View,
        private val listener: PostInteractionListener?
    ) : RecyclerView.ViewHolder(itemView) {

        private val ivProfilePhoto: ImageView = itemView.findViewById(R.id.ivProfilePhoto)
        private val tvAuthor: TextView = itemView.findViewById(R.id.tvAuthor)
        private val tvTimestamp: TextView = itemView.findViewById(R.id.tvTimestamp)
        private val tvCaption: TextView = itemView.findViewById(R.id.tvContent)
        private val viewPagerMedia: ViewPager2 = itemView.findViewById(R.id.viewPagerMedia)
        private val flPageIndicatorsContainer: android.widget.FrameLayout = itemView.findViewById(R.id.flPageIndicatorsContainer)
        private val llPageIndicators: LinearLayout = itemView.findViewById(R.id.llPageIndicators)
        private val videoView: androidx.media3.ui.PlayerView? = itemView.findViewById(R.id.videoView)
        private var videoViewHolder: com.livein.tenant.home.ui.viewholders.VideoPostViewHolder? = null

        // Interaction UI elements
        private val llLike: LinearLayout = itemView.findViewById(R.id.llLike)
        private val ivLike: ImageView = itemView.findViewById(R.id.ivLike)
        private val tvLikeCount: TextView = itemView.findViewById(R.id.tvLikeCount)
        private val llComment: LinearLayout = itemView.findViewById(R.id.llComment)
        private val tvCommentCount: TextView = itemView.findViewById(R.id.tvCommentCount)
        private val llShare: LinearLayout = itemView.findViewById(R.id.llShare)

        init {
            // Set click listeners with position validation
            llLike.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                listener?.onLikeClick(getItem(position).postId)
            }

            llComment.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                listener?.onCommentClick(getItem(position).postId)
            }

            llShare.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                listener?.onShareClick(getItem(position).postId)
            }

            itemView.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                listener?.onPostClick(getItem(position).postId)
            }

            // Media click handling for ViewPager2
            viewPagerMedia.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    // Update page indicators when page changes
                    val postPosition = adapterPosition
                    if (postPosition != RecyclerView.NO_POSITION) {
                        val post = getItem(postPosition)
                        updatePageIndicators(post.media.size, position)
                    }
                }
            })
        }

        fun bind(post: SocialPost, isLiked: Boolean) {
            // Author info
            tvAuthor.text = post.author.name
            
            // Profile photo
            if (post.author.profilePhoto.isNotEmpty()) {
                Glide.with(itemView.context)
                    .load(post.author.profilePhoto)
                    .circleCrop()
                    .placeholder(R.drawable.ic_account_circle)
                    .error(R.drawable.ic_account_circle)
                    .into(ivProfilePhoto)
            } else {
                ivProfilePhoto.setImageResource(R.drawable.ic_account_circle)
            }
            
            // Timestamp
            post.createdAt?.let { timestamp ->
                val date = timestamp.toDate()
                val format = SimpleDateFormat("MMM dd 'at' hh:mm a", Locale.getDefault())
                tvTimestamp.text = format.format(date)
            } ?: run {
                tvTimestamp.text = ""
            }
            
            // Caption
            tvCaption.text = post.caption

            // Bind like state and count
            tvLikeCount.text = formatCount(post.likeCount)
            updateLikeIcon(isLiked)

            // Bind comment count
            tvCommentCount.text = formatCount(post.commentCount)

            // Handle media
            if (post.media.isEmpty()) {
                viewPagerMedia.visibility = View.GONE
                flPageIndicatorsContainer.visibility = View.GONE
                videoView?.visibility = View.GONE
                videoViewHolder?.releasePlayer()
            } else {
                if (post.type == "video" && post.media.isNotEmpty()) {
                    // Show video player with ExoPlayer (full-width Instagram style)
                    viewPagerMedia.visibility = View.GONE
                    flPageIndicatorsContainer.visibility = View.GONE
                    videoView?.visibility = View.VISIBLE
                    
                    // Initialize or reuse video holder
                    if (videoView != null) {
                        if (videoViewHolder == null) {
                            videoViewHolder = com.livein.tenant.home.ui.viewholders.VideoPostViewHolder(
                                itemView,
                                videoView
                            )
                        }
                        val videoMedia = post.media.first()
                        videoViewHolder?.bind(videoMedia, shouldAutoPlay = false)
                    }
                } else {
                    // Show image ViewPager2 (Instagram-style swipeable)
                    videoView?.visibility = View.GONE
                    videoViewHolder?.releasePlayer()
                    viewPagerMedia.visibility = View.VISIBLE
                    
                    // Setup ViewPager2 with MediaViewPagerAdapter
                    val mediaAdapter = MediaViewPagerAdapter(post.media)
                    viewPagerMedia.adapter = mediaAdapter
                    
                    // Setup page indicators
                    if (post.media.size > 1) {
                        flPageIndicatorsContainer.visibility = View.VISIBLE
                        updatePageIndicators(post.media.size, 0)
                    } else {
                        flPageIndicatorsContainer.visibility = View.GONE
                    }
                    
                    // Media click is handled by post click - clicking anywhere on media navigates to detail
                }
            }
        }

        private fun updateLikeIcon(isLiked: Boolean) {
            // Use heart icon - filled when liked, outline when not
            val iconRes = if (isLiked) {
                R.drawable.ic_heart_filled
            } else {
                R.drawable.ic_heart_outline
            }
            
            // Animate like button with scale animation
            ivLike.animate()
                .scaleX(1.3f)
                .scaleY(1.3f)
                .setDuration(150)
                .withEndAction {
                    ivLike.setImageResource(iconRes)
                    ivLike.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(150)
                        .start()
                }
                .start()
        }

        private fun formatCount(count: Int): String {
            return when {
                count >= 1000000 -> "${count / 1000000}M"
                count >= 1000 -> "${count / 1000}K"
                else -> count.toString()
            }
        }

        private fun updatePageIndicators(totalPages: Int, currentPage: Int) {
            llPageIndicators.removeAllViews()
            
            if (totalPages <= 1) {
                llPageIndicators.visibility = View.GONE
                return
            }
            
            llPageIndicators.visibility = View.VISIBLE
            
            for (i in 0 until totalPages) {
                val dot = View(itemView.context).apply {
                    val size = 8.dpToPx(itemView.context)
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginEnd = 4.dpToPx(itemView.context)
                    }
                    background = if (i == currentPage) {
                        android.graphics.drawable.GradientDrawable().apply {
                            shape = android.graphics.drawable.GradientDrawable.OVAL
                            setColor(itemView.context.getColor(R.color.md3_primary))
                        }
                    } else {
                        android.graphics.drawable.GradientDrawable().apply {
                            shape = android.graphics.drawable.GradientDrawable.OVAL
                            setColor(itemView.context.getColor(android.R.color.darker_gray))
                        }
                    }
                }
                llPageIndicators.addView(dot)
            }
        }
        
        private fun Int.dpToPx(context: android.content.Context): Int {
            return (this * context.resources.displayMetrics.density).toInt()
        }

        fun releaseVideoPlayer() {
            videoViewHolder?.releasePlayer()
            videoViewHolder = null
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<SocialPost>() {
        override fun areItemsTheSame(old: SocialPost, new: SocialPost) =
            old.postId == new.postId

        override fun areContentsTheSame(old: SocialPost, new: SocialPost) =
            old == new
    }
}
