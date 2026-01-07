package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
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

interface ProfilePostInteractionListener {
    fun onEditClick(postId: String, currentCaption: String)
    fun onDeleteClick(postId: String)
    fun onPostClick(postId: String)
    fun onMediaClick(postId: String, mediaIndex: Int)
}

class ProfilePostAdapter(
    private val interactionListener: ProfilePostInteractionListener? = null
) : ListAdapter<SocialPost, ProfilePostAdapter.PostViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post_profile, parent, false)
        return PostViewHolder(view, interactionListener)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = getItem(position)
        holder.bind(post)
        
        // Add fade-in animation
        holder.itemView.alpha = 0f
        holder.itemView.animate()
            .alpha(1f)
            .setDuration(300)
            .setStartDelay((position * 50).toLong().coerceAtMost(300))
            .start()
    }

    override fun onViewRecycled(holder: PostViewHolder) {
        super.onViewRecycled(holder)
        holder.releaseVideoPlayer()
    }

    inner class PostViewHolder(
        itemView: View,
        private val listener: ProfilePostInteractionListener?
    ) : RecyclerView.ViewHolder(itemView) {

        private val ivProfilePhoto: ImageView = itemView.findViewById(R.id.ivProfilePhoto)
        private val tvAuthor: TextView = itemView.findViewById(R.id.tvAuthor)
        private val tvTimestamp: TextView = itemView.findViewById(R.id.tvTimestamp)
        private val tvCaption: TextView = itemView.findViewById(R.id.tvContent)
        private val ivMenu: ImageView = itemView.findViewById(R.id.ivMenu)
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
            // Menu click listener
            ivMenu.setOnClickListener {
                showMenu(it)
            }

            itemView.setOnClickListener {
                val position = adapterPosition
                if (position == RecyclerView.NO_POSITION) return@setOnClickListener
                listener?.onPostClick(getItem(position).postId)
            }

            // Media click handling
            viewPagerMedia.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    val postPosition = adapterPosition
                    if (postPosition != RecyclerView.NO_POSITION) {
                        val post = getItem(postPosition)
                        updatePageIndicators(post.media.size, position)
                    }
                }
            })
        }

        fun bind(post: SocialPost) {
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

            // Like and comment counts
            tvLikeCount.text = formatCount(post.likeCount)
            tvCommentCount.text = formatCount(post.commentCount)

            // Handle media
            if (post.media.isEmpty()) {
                viewPagerMedia.visibility = View.GONE
                flPageIndicatorsContainer.visibility = View.GONE
                videoView?.visibility = View.GONE
                videoViewHolder?.releasePlayer()
            } else {
                if (post.type == "video" && post.media.isNotEmpty()) {
                    viewPagerMedia.visibility = View.GONE
                    flPageIndicatorsContainer.visibility = View.GONE
                    videoView?.visibility = View.VISIBLE
                    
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
                    videoView?.visibility = View.GONE
                    videoViewHolder?.releasePlayer()
                    viewPagerMedia.visibility = View.VISIBLE
                    
                    val mediaAdapter = MediaViewPagerAdapter(post.media)
                    viewPagerMedia.adapter = mediaAdapter
                    
                    if (post.media.size > 1) {
                        flPageIndicatorsContainer.visibility = View.VISIBLE
                        updatePageIndicators(post.media.size, 0)
                    } else {
                        flPageIndicatorsContainer.visibility = View.GONE
                    }
                }
            }
        }

        private fun showMenu(view: View) {
            val position = adapterPosition
            if (position == RecyclerView.NO_POSITION) return
            
            val post = getItem(position)
            val popupMenu = PopupMenu(view.context, view)
            popupMenu.menuInflater.inflate(R.menu.menu_post_options, popupMenu.menu)
            
            popupMenu.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.menu_edit -> {
                        listener?.onEditClick(post.postId, post.caption)
                        true
                    }
                    R.id.menu_delete -> {
                        listener?.onDeleteClick(post.postId)
                        true
                    }
                    else -> false
                }
            }
            
            popupMenu.show()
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

