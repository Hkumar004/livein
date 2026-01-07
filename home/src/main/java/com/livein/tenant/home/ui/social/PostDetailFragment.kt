package com.livein.tenant.home.ui.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.data.StorageHelper
import com.livein.tenant.home.data.model.SocialPost
import com.livein.tenant.home.data.repository.impl.SocialRepository
import com.livein.tenant.home.ui.adapters.MediaViewPagerAdapter
import com.livein.tenant.home.ui.viewmodels.PostDetailViewModel
import com.livein.tenant.home.ui.viewholders.VideoPostViewHolder
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PostDetailFragment : Fragment(R.layout.fragment_post_detail) {

    private val viewModel: PostDetailViewModel by viewModels()
    private val repository = SocialRepository()
    private val auth = FirebaseAuth.getInstance()
    private var postId: String? = null
    private var currentPost: SocialPost? = null

    // UI References
    private lateinit var ivProfilePhoto: ImageView
    private lateinit var tvAuthor: TextView
    private lateinit var tvTimestamp: TextView
    private lateinit var tvCaption: TextView
    private lateinit var viewPagerMedia: ViewPager2
    private lateinit var videoView: androidx.media3.ui.PlayerView
    private lateinit var llLike: LinearLayout
    private lateinit var ivLike: ImageView
    private lateinit var tvLikeCount: TextView
    private lateinit var llComment: LinearLayout
    private lateinit var tvCommentCount: TextView
    private lateinit var llShare: LinearLayout
    private lateinit var ivMenu: ImageView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvError: TextView
    
    private var exoPlayer: ExoPlayer? = null
    private var playWhenReady = true
    private var currentWindow = 0
    private var playbackPosition = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            postId = it.getString("postId")
        }
        
        // Restore player state if available
        savedInstanceState?.let {
            playWhenReady = it.getBoolean(KEY_PLAY_WHEN_READY, true)
            currentWindow = it.getInt(KEY_CURRENT_WINDOW, 0)
            playbackPosition = it.getLong(KEY_PLAYBACK_POSITION, 0L)
        }
    }
    
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        exoPlayer?.let { player ->
            outState.putBoolean(KEY_PLAY_WHEN_READY, player.playWhenReady)
            outState.putInt(KEY_CURRENT_WINDOW, player.currentMediaItemIndex)
            outState.putLong(KEY_PLAYBACK_POSITION, player.currentPosition)
        }
    }
    
    companion object {
        private const val KEY_PLAY_WHEN_READY = "play_when_ready"
        private const val KEY_CURRENT_WINDOW = "current_window"
        private const val KEY_PLAYBACK_POSITION = "playback_position"
        
        fun newInstance(postId: String) = PostDetailFragment().apply {
            arguments = bundleOf("postId" to postId)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize UI references
        ivProfilePhoto = view.findViewById(R.id.ivProfilePhoto)
        tvAuthor = view.findViewById(R.id.tvAuthor)
        tvTimestamp = view.findViewById(R.id.tvTimestamp)
        tvCaption = view.findViewById(R.id.tvCaption)
        viewPagerMedia = view.findViewById(R.id.viewPagerMedia)
        videoView = view.findViewById(R.id.videoView)
        llLike = view.findViewById(R.id.llLike)
        ivLike = view.findViewById(R.id.ivLike)
        tvLikeCount = view.findViewById(R.id.tvLikeCount)
        llComment = view.findViewById(R.id.llComment)
        tvCommentCount = view.findViewById(R.id.tvCommentCount)
        llShare = view.findViewById(R.id.llShare)
        ivMenu = view.findViewById(R.id.ivMenu)
        progressBar = view.findViewById(R.id.progressBar)
        tvError = view.findViewById(R.id.tvError)

        // Setup click listeners
        llLike.setOnClickListener {
            postId?.let { viewModel.toggleLike(it) }
        }

        llComment.setOnClickListener {
            showCommentsBottomSheet()
        }

        llShare.setOnClickListener {
            showShareDialog()
        }

        ivMenu.setOnClickListener {
            showMenu(it)
        }

        // Observe ViewModel
        observeViewModel()

        // Load post
        postId?.let {
            viewModel.loadPost(it)
        } ?: run {
            showError("Post ID not provided")
        }
    }

    private fun observeViewModel() {
        // Observe post
        viewModel.post.observe(viewLifecycleOwner) { post ->
            post?.let { displayPost(it) }
        }

        // Observe loading
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }

        // Observe error
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let { showError(it) }
        }

        // Observe like state
        viewModel.isLiked.observe(viewLifecycleOwner) { isLiked ->
            updateLikeIcon(isLiked)
        }
    }

    private fun displayPost(post: SocialPost) {
        currentPost = post
        
        // Author info
        tvAuthor.text = post.author.name
        if (post.author.profilePhoto.isNotEmpty()) {
            Glide.with(requireContext())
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
            val format = SimpleDateFormat("MMM dd, yyyy 'at' hh:mm a", Locale.getDefault())
            tvTimestamp.text = format.format(date)
        }

        // Caption
        tvCaption.text = post.caption

        // Show menu button if post belongs to current user
        val currentUserId = auth.currentUser?.uid
        val isOwnPost = currentUserId != null && post.authorId == currentUserId
        ivMenu.visibility = if (isOwnPost) View.VISIBLE else View.GONE

        // Like and comment counts
        tvLikeCount.text = formatCount(post.likeCount)
        tvCommentCount.text = formatCount(post.commentCount)

        // Media
        if (post.media.isNotEmpty()) {
            if (post.type == "video") {
                // Show video player with ExoPlayer
                viewPagerMedia.visibility = View.GONE
                videoView.visibility = View.VISIBLE
                setupVideoPlayer(post.media.first())
            } else {
                // Show image ViewPager
                videoView.visibility = View.GONE
                releaseVideoPlayer()
                viewPagerMedia.visibility = View.VISIBLE
                setupMediaViewPager(post.media)
            }
        } else {
            viewPagerMedia.visibility = View.GONE
            videoView.visibility = View.GONE
            releaseVideoPlayer()
        }
    }

    private fun setupMediaViewPager(media: List<com.livein.tenant.home.data.model.MediaItem>) {
        // ViewPager2 uses RecyclerView.Adapter internally
        val adapter = MediaViewPagerAdapter(media)
        viewPagerMedia.adapter = adapter
    }

    private fun setupVideoPlayer(media: com.livein.tenant.home.data.model.MediaItem) {
        releaseVideoPlayer()
        
        if (!::videoView.isInitialized) return
        
        exoPlayer = ExoPlayer.Builder(requireContext()).build().apply {
            val mediaItem = MediaItem.fromUri(media.url)
            setMediaItem(mediaItem)
            seekTo(currentWindow, playbackPosition)
            prepare()
            playWhenReady = this@PostDetailFragment.playWhenReady
            
            addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    // Handle playback errors gracefully
                    pause()
                }
            })
        }
        
        // Configure PlayerView
        videoView.player = exoPlayer
        videoView.useController = true
        videoView.controllerShowTimeoutMs = 3000
        videoView.controllerAutoShow = true
    }

    private fun releaseVideoPlayer() {
        exoPlayer?.let { player ->
            playbackPosition = player.currentPosition
            currentWindow = player.currentMediaItemIndex
            playWhenReady = player.playWhenReady
            player.release()
        }
        exoPlayer = null
        if (::videoView.isInitialized) {
            videoView.player = null
        }
    }

    private fun updateLikeIcon(isLiked: Boolean) {
        val iconRes = if (isLiked) {
            R.drawable.ic_heart_filled
        } else {
            R.drawable.ic_heart_outline
        }
        
        // Animate like button with scale animation
        ivLike.animate()
            .scaleX(1.2f)
            .scaleY(1.2f)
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

    private fun showError(message: String) {
        tvError.text = message
        tvError.visibility = View.VISIBLE
        Snackbar.make(requireView(), message, Snackbar.LENGTH_LONG)
            .setAction("Retry") {
                postId?.let { viewModel.loadPost(it) }
            }
            .show()
    }

    private fun showCommentsBottomSheet() {
        postId?.let {
            val bottomSheet = CommentsBottomSheet.newInstance(it)
            bottomSheet.show(parentFragmentManager, "CommentsBottomSheet")
        }
    }

    private fun showShareDialog() {
        postId?.let {
            val shareDialog = ShareDialogFragment.newInstance(it)
            shareDialog.show(parentFragmentManager, "ShareDialog")
        }
    }

    private fun showMenu(view: View) {
        val post = currentPost ?: return
        val popupMenu = PopupMenu(requireContext(), view)
        popupMenu.menuInflater.inflate(R.menu.menu_post_options, popupMenu.menu)
        
        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.menu_edit -> {
                    val editDialog = EditPostDialogFragment.newInstance(post.postId, post.caption)
                    editDialog.setOnSaveListener { newCaption ->
                        repository.updatePostCaption(
                            postId = post.postId,
                            newCaption = newCaption,
                            onSuccess = {
                                // Update UI
                                tvCaption.text = newCaption
                                currentPost = post.copy(caption = newCaption)
                                Snackbar.make(requireView(), "Post updated", Snackbar.LENGTH_SHORT).show()
                            },
                            onError = { exception ->
                                Snackbar.make(requireView(), "Failed to update post: ${exception.message}", Snackbar.LENGTH_LONG).show()
                            }
                        )
                    }
                    editDialog.show(parentFragmentManager, "EditPostDialog")
                    true
                }
                R.id.menu_delete -> {
                    val deleteDialog = DeletePostDialogFragment.newInstance()
                    deleteDialog.setOnDeleteListener {
                        val societyId = SharedPrefManager.getString("societyId") ?: ""
                        if (societyId.isNotEmpty()) {
                            deletePost(post.postId, societyId)
                        } else {
                            Snackbar.make(requireView(), "Failed to get society ID", Snackbar.LENGTH_SHORT).show()
                        }
                    }
                    deleteDialog.show(parentFragmentManager, "DeletePostDialog")
                    true
                }
                else -> false
            }
        }
        
        popupMenu.show()
    }

    private fun deletePost(postId: String, societyId: String) {
        val post = currentPost ?: return
        
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                // Delete storage files first
                withContext(Dispatchers.IO) {
                    StorageHelper.deletePostMedia(societyId, postId, post.media)
                }

                // Then delete Firestore data
                repository.deletePost(
                    postId = postId,
                    onSuccess = {
                        Snackbar.make(requireView(), "Post deleted", Snackbar.LENGTH_SHORT).show()
                        // Navigate back
                        activity?.onBackPressed()
                    },
                    onError = { exception ->
                        Snackbar.make(requireView(), "Failed to delete post: ${exception.message}", Snackbar.LENGTH_LONG).show()
                    }
                )
            } catch (e: Exception) {
                Snackbar.make(requireView(), "Failed to delete post: ${e.message}", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        exoPlayer?.let { player ->
            playWhenReady = player.playWhenReady
            playbackPosition = player.currentPosition
            currentWindow = player.currentMediaItemIndex
            player.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        exoPlayer?.let { player ->
            if (playWhenReady) {
                player.play()
            }
        }
    }
    
    override fun onStop() {
        super.onStop()
        exoPlayer?.pause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        releaseVideoPlayer()
    }

}
