package com.livein.tenant.home.ui.social

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.home.R
import com.livein.tenant.home.ui.adapters.PostInteractionListener
import com.livein.tenant.home.ui.adapters.SocialFeedAdapter
import com.livein.tenant.home.ui.viewmodels.SocialFeedViewModel

class SocialFeedFragment : Fragment(R.layout.fragment_social_feed) {

    private lateinit var adapter: SocialFeedAdapter
    private val viewModel: SocialFeedViewModel by viewModels()
    
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var errorView: View

    private val interactionListener = object : PostInteractionListener {
        override fun onLikeClick(postId: String) {
            viewModel.toggleLike(postId)
        }

        override fun onCommentClick(postId: String) {
            // Show comments bottom sheet
            val bottomSheet = CommentsBottomSheet.newInstance(postId)
            bottomSheet.show(parentFragmentManager, "CommentsBottomSheet")
        }

        override fun onShareClick(postId: String) {
            // TODO: Implement share functionality in Phase 6
            showShareDialog(postId)
        }

        override fun onPostClick(postId: String) {
            navigateToPostDetail(postId)
        }

        override fun onMediaClick(postId: String, mediaIndex: Int) {
            // Navigate to post detail and show media at index
            navigateToPostDetail(postId, mediaIndex = mediaIndex)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById<RecyclerView>(R.id.SocialRecyclerView)
        emptyView = view.findViewById<View>(R.id.emptyView)
        errorView = view.findViewById<View>(R.id.errorView)
        val tvError = view.findViewById<TextView>(R.id.tvError)
        val btnRetry = view.findViewById<com.google.android.material.button.MaterialButton>(R.id.btnRetry)
        val swipeRefresh = view.findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)
        val fabCreatePost = view.findViewById<FloatingActionButton>(R.id.fabCreatePost)

        fabCreatePost.setOnClickListener {
            (activity as? AppNavigator)
                ?.navigateTo(Destination.CreatePostFragment)
        }

        adapter = SocialFeedAdapter(interactionListener)

        recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SocialFeedFragment.adapter
            // Add item animations
            itemAnimator = androidx.recyclerview.widget.DefaultItemAnimator().apply {
                addDuration = 300
                removeDuration = 300
                moveDuration = 300
                changeDuration = 300
            }
            // Add item decoration for spacing (Instagram-like)
            addItemDecoration(object : androidx.recyclerview.widget.RecyclerView.ItemDecoration() {
                override fun getItemOffsets(
                    outRect: android.graphics.Rect,
                    view: View,
                    parent: androidx.recyclerview.widget.RecyclerView,
                    state: androidx.recyclerview.widget.RecyclerView.State
                ) {
                    outRect.top = 0
                    outRect.bottom = 0
                    outRect.left = 0
                    outRect.right = 0
                }
            })
        }

        // Observe posts
        viewModel.posts.observe(viewLifecycleOwner) { posts ->
            adapter.submitList(posts)
            updateUIState()
        }

        // Observe like states and update adapter
        viewModel.likeStates.observe(viewLifecycleOwner) { likeStates ->
            adapter.updateLikeStates(likeStates)
        }

        // Observe loading state
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            swipeRefresh.isRefreshing = loading
            updateUIState()
        }

        // Observe empty state
        viewModel.empty.observe(viewLifecycleOwner) { isEmpty ->
            updateUIState()
        }

        // Observe errors
        viewModel.error.observe(viewLifecycleOwner) { errorMessage ->
            if (errorMessage != null) {
                tvError.text = errorMessage
            }
            updateUIState()
        }

        // Retry button
        btnRetry.setOnClickListener {
            viewModel.retry()
        }

        // Observe retry availability
        viewModel.retryAvailable.observe(viewLifecycleOwner) { available ->
            btnRetry.isEnabled = available
        }

        // Scroll pagination
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(rv, dx, dy)
                if (!rv.canScrollVertically(1)) {
                    viewModel.loadMore()
                }
            }
        })

        // Pull to Refresh
        swipeRefresh.setOnRefreshListener {
            viewModel.refresh()
        }

        viewModel.initFeed()
    }

    private fun navigateToPostDetail(
        postId: String,
        focusComments: Boolean = false,
        mediaIndex: Int = -1
    ) {
        val navigator = activity as? AppNavigator
        navigator?.navigateTo(Destination.PostDetailFragment(postId))
    }

    private fun showShareDialog(postId: String) {
        val shareDialog = ShareDialogFragment.newInstance(postId)
        shareDialog.show(parentFragmentManager, "ShareDialog")
    }

    // Helper function to update UI state based on all conditions
    private fun updateUIState() {
        val isLoading = viewModel.loading.value == true
        val hasError = viewModel.error.value != null
        val isEmpty = viewModel.empty.value == true
        val posts = viewModel.posts.value ?: emptyList()

        when {
            hasError -> {
                // Show error state
                errorView.visibility = View.VISIBLE
                emptyView.visibility = View.GONE
                recyclerView.visibility = View.GONE
            }
            !isLoading && isEmpty && posts.isEmpty() -> {
                // Show empty state (not loading, no error, no posts)
                emptyView.visibility = View.VISIBLE
                errorView.visibility = View.GONE
                recyclerView.visibility = View.GONE
            }
            else -> {
                // Show posts
                emptyView.visibility = View.GONE
                errorView.visibility = View.GONE
                recyclerView.visibility = if (posts.isNotEmpty()) View.VISIBLE else View.GONE
            }
        }
    }
}