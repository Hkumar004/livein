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
import com.livein.tenant.home.data.model.SocialPost

interface GridPostClickListener {
    fun onPostClick(postId: String)
}

class ProfilePostGridAdapter(
    private val clickListener: GridPostClickListener? = null
) : ListAdapter<SocialPost, ProfilePostGridAdapter.GridPostViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GridPostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post_grid, parent, false)
        return GridPostViewHolder(view, clickListener)
    }

    override fun onBindViewHolder(holder: GridPostViewHolder, position: Int) {
        val post = getItem(position)
        holder.bind(post)
    }

    inner class GridPostViewHolder(
        itemView: View,
        private val clickListener: GridPostClickListener?
    ) : RecyclerView.ViewHolder(itemView) {

        private val ivThumbnail: ImageView = itemView.findViewById(R.id.ivThumbnail)
        private val ivVideoIndicator: ImageView = itemView.findViewById(R.id.ivVideoIndicator)

        init {
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    clickListener?.onPostClick(getItem(position).postId)
                }
            }
        }

        fun bind(post: SocialPost) {
            // Show thumbnail of first media item
            if (post.media.isNotEmpty()) {
                val firstMedia = post.media.first()
                Glide.with(itemView.context)
                    .load(firstMedia.url)
                    .centerCrop()
                    .placeholder(R.drawable.ic_new_post)
                    .error(R.drawable.ic_new_post)
                    .into(ivThumbnail)

                // Show video indicator if it's a video post
                if (post.type == "video") {
                    ivVideoIndicator.visibility = View.VISIBLE
                } else {
                    ivVideoIndicator.visibility = View.GONE
                }
            } else {
                // No media - show placeholder
                ivThumbnail.setImageResource(R.drawable.ic_new_post)
                ivVideoIndicator.visibility = View.GONE
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<SocialPost>() {
        override fun areItemsTheSame(old: SocialPost, new: SocialPost) =
            old.postId == new.postId

        override fun areContentsTheSame(old: SocialPost, new: SocialPost) =
            old == new
    }
}

