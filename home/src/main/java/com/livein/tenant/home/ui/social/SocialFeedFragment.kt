package com.livein.tenant.home.ui.social

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.viewModels
import androidx.navigation.Navigation
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.firestore.DocumentSnapshot
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.home.R
import com.livein.tenant.home.data.repository.impl.SocialRepository
import com.livein.tenant.home.ui.adapters.SocialFeedAdapter
import com.livein.tenant.home.ui.viewmodels.SocialFeedViewModel

class SocialFeedFragment : Fragment(R.layout.fragment_social_feed) {

    private lateinit var adapter: SocialFeedAdapter
    private val viewModel: SocialFeedViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val recyclerView = view.findViewById<RecyclerView>(R.id.SocialRecyclerView)
        val emptyView = view.findViewById<TextView>(R.id.emptyView)
        val swipeRefresh = view.findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)
        val fabCreatePost = view.findViewById<FloatingActionButton>(R.id.fabCreatePost)

        fabCreatePost.setOnClickListener {
            (activity as? AppNavigator)
                ?.navigateTo(Destination.CreatePostFragment)
        }

        adapter = SocialFeedAdapter()

        recyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@SocialFeedFragment.adapter
        }

        viewModel.posts.observe(viewLifecycleOwner) { posts ->
            adapter.submitList(posts)
            recyclerView.visibility = if (posts.isEmpty()) View.GONE else View.VISIBLE
        }

        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            swipeRefresh.isRefreshing = loading
        }

        viewModel.empty.observe(viewLifecycleOwner) { isEmpty ->
            emptyView.visibility = if (isEmpty) View.VISIBLE else View.GONE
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
}