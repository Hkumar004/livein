package com.livein.tenant.home.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.SocialComment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommentsAdapter : ListAdapter<SocialComment, CommentsAdapter.CommentViewHolder>(DiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CommentViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_comment, parent, false)
        return CommentViewHolder(view)
    }

    override fun onBindViewHolder(holder: CommentViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class CommentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivProfilePhoto: ImageView = itemView.findViewById(R.id.ivProfilePhoto)
        private val tvUserName: TextView = itemView.findViewById(R.id.tvUserName)
        private val tvCommentText: TextView = itemView.findViewById(R.id.tvCommentText)
        private val tvTimestamp: TextView = itemView.findViewById(R.id.tvTimestamp)

        fun bind(comment: SocialComment) {
            tvUserName.text = comment.userName
            tvCommentText.text = comment.text

            // Profile photo - simple grey placeholder
            if (comment.userProfilePhoto.isNotEmpty()) {
                Glide.with(itemView.context)
                    .load(comment.userProfilePhoto)
                    .circleCrop()
                    .placeholder(R.drawable.ic_account_circle)
                    .error(R.drawable.ic_account_circle)
                    .into(ivProfilePhoto)
            } else {
                ivProfilePhoto.setImageResource(R.drawable.ic_account_circle)
            }

            // Timestamp - simple format like "10 hr ago"
            comment.createdAt?.let { timestamp ->
                val date = timestamp.toDate()
                val now = Date()
                val diff = now.time - date.time
                val seconds = diff / 1000
                val minutes = seconds / 60
                val hours = minutes / 60
                val days = hours / 24
                
                tvTimestamp.text = when {
                    days > 0 -> "${days}d ago"
                    hours > 0 -> "${hours}hr ago"
                    minutes > 0 -> "${minutes}min ago"
                    else -> "just now"
                }
            } ?: run {
                tvTimestamp.text = ""
            }
        }
    }

    class DiffCallback : DiffUtil.ItemCallback<SocialComment>() {
        override fun areItemsTheSame(old: SocialComment, new: SocialComment) =
            old.commentId == new.commentId

        override fun areContentsTheSame(old: SocialComment, new: SocialComment) =
            old == new
    }
}

