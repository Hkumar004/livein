package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.SocialPost

class SocialFeedAdapter :
    ListAdapter<SocialPost, SocialFeedAdapter.PostViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_post, parent, false)
        return PostViewHolder(view)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PostViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val tvAuthor: TextView = itemView.findViewById(R.id.tvAuthor)
        private val tvCaption: TextView = itemView.findViewById(R.id.tvContent)
        private val rvMedia: RecyclerView = itemView.findViewById(R.id.rvMedia)

        private val mediaAdapter = FeedMediaAdapter()

        init {
            rvMedia.layoutManager =
                LinearLayoutManager(itemView.context, LinearLayoutManager.HORIZONTAL, false)
            rvMedia.adapter = mediaAdapter
        }

        fun bind(post: SocialPost) {
            tvAuthor.text = post.author.name
            tvCaption.text = post.caption

            if (post.media.isEmpty()) {
                rvMedia.visibility = View.GONE
            } else {
                rvMedia.visibility = View.VISIBLE
                mediaAdapter.submitList(post.media)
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
