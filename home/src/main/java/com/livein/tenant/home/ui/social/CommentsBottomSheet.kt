package com.livein.tenant.home.ui.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.text.TextWatcher
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.SocialComment
import com.livein.tenant.home.data.repository.impl.SocialRepository
import com.livein.tenant.home.ui.adapters.CommentsAdapter
import com.livein.tenant.home.ui.viewmodels.PostDetailViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommentsBottomSheet : BottomSheetDialogFragment() {

    private var postId: String? = null
    private lateinit var commentsAdapter: CommentsAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var etComment: EditText
    private lateinit var btnSend: com.google.android.material.button.MaterialButton
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty: TextView
    private lateinit var btnLoadMore: com.google.android.material.button.MaterialButton
    private val repository = SocialRepository()
    private val auth = FirebaseAuth.getInstance()
    private var commentsListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var lastVisibleDoc: com.google.firebase.firestore.DocumentSnapshot? = null
    private var isLoadingMore = false
    private var hasMoreComments = true

    companion object {
        private const val ARG_POST_ID = "postId"

        fun newInstance(postId: String) = CommentsBottomSheet().apply {
            arguments = Bundle().apply {
                putString(ARG_POST_ID, postId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            postId = it.getString(ARG_POST_ID)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.bottom_sheet_comments, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        recyclerView = view.findViewById(R.id.rvComments)
        etComment = view.findViewById(R.id.etComment)
        btnSend = view.findViewById(R.id.btnSend)
        progressBar = view.findViewById(R.id.progressBar)
        tvEmpty = view.findViewById(R.id.tvEmpty)
        btnLoadMore = view.findViewById(R.id.btnLoadMore)

        commentsAdapter = CommentsAdapter()
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = commentsAdapter

        btnSend.setOnClickListener {
            sendComment()
        }


        btnLoadMore.setOnClickListener {
            loadMoreComments()
        }

        // Setup scroll listener for pagination
        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                val layoutManager = recyclerView.layoutManager as? LinearLayoutManager
                if (layoutManager != null) {
                    val visibleItemCount = layoutManager.childCount
                    val totalItemCount = layoutManager.itemCount
                    val firstVisibleItem = layoutManager.findFirstVisibleItemPosition()

                    // Load more when scrolled near bottom
                    if (!isLoadingMore && hasMoreComments && 
                        (visibleItemCount + firstVisibleItem) >= totalItemCount - 3) {
                        loadMoreComments()
                    }
                }
            }
        })

        postId?.let {
            // Load initial comments with pagination
            loadInitialComments(it)
            // Also setup real-time listener for new comments
            setupRealtimeComments(it)
        }
    }

    private fun loadInitialComments(postId: String) {
        progressBar.visibility = View.VISIBLE
        tvEmpty.visibility = View.GONE
        btnLoadMore.visibility = View.GONE

        repository.getComments(
            postId = postId,
            lastVisibleDoc = null,
            onSuccess = { comments, lastDoc ->
                progressBar.visibility = View.GONE
                lastVisibleDoc = lastDoc
                hasMoreComments = comments.size >= 20 // Assuming page size is 20
                
                if (comments.isEmpty()) {
                    tvEmpty.visibility = View.VISIBLE
                } else {
                    tvEmpty.visibility = View.GONE
                    commentsAdapter.submitList(comments)
                    btnLoadMore.visibility = if (hasMoreComments) View.VISIBLE else View.GONE
                }
            },
            onError = { exception ->
                progressBar.visibility = View.GONE
                Snackbar.make(requireView(), "Failed to load comments: ${exception.message}", Snackbar.LENGTH_SHORT)
                    .show()
            }
        )
    }

    private fun loadMoreComments() {
        val currentPostId = postId ?: return
        if (isLoadingMore || !hasMoreComments || lastVisibleDoc == null) return

        isLoadingMore = true
        btnLoadMore.isEnabled = false

        repository.getComments(
            postId = currentPostId,
            lastVisibleDoc = lastVisibleDoc,
            onSuccess = { newComments, lastDoc ->
                isLoadingMore = false
                btnLoadMore.isEnabled = true
                
                if (newComments.isEmpty()) {
                    hasMoreComments = false
                    btnLoadMore.visibility = View.GONE
                } else {
                    lastVisibleDoc = lastDoc
                    hasMoreComments = newComments.size >= 20
                    
                    // Append new comments to existing list
                    val currentComments = commentsAdapter.currentList.toMutableList()
                    currentComments.addAll(newComments)
                    commentsAdapter.submitList(currentComments)
                    
                    btnLoadMore.visibility = if (hasMoreComments) View.VISIBLE else View.GONE
                }
            },
            onError = { exception ->
                isLoadingMore = false
                btnLoadMore.isEnabled = true
                Snackbar.make(requireView(), "Failed to load more comments: ${exception.message}", Snackbar.LENGTH_SHORT)
                    .show()
            }
        )
    }

    private fun setupRealtimeComments(postId: String) {
        // Store listener for cleanup - this will update when new comments are added
        commentsListener = repository.listenToComments(postId) { allComments ->
            // Only update if we're showing all comments (not paginated view)
            // For pagination, we'll rely on loadMoreComments
            if (lastVisibleDoc == null) {
                // Initial load - update with all comments
                if (allComments.isEmpty()) {
                    tvEmpty.visibility = View.VISIBLE
                } else {
                    tvEmpty.visibility = View.GONE
                    commentsAdapter.submitList(allComments)
                }
            }
        }
    }

    private fun getUserProfilePhoto(userId: String, onComplete: (String) -> Unit) {
        // Try to get from Firebase Realtime Database first
        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(userId)
            .child("profilePhoto")
            .get()
            .addOnSuccessListener { snapshot ->
                val photoUrl = snapshot.getValue(String::class.java) ?: ""
                if (photoUrl.isNotEmpty()) {
                    onComplete(photoUrl)
                } else {
                    // Fallback to FirebaseAuth photoUrl
                    val authPhotoUrl = auth.currentUser?.photoUrl?.toString() ?: ""
                    onComplete(authPhotoUrl)
                }
            }
            .addOnFailureListener {
                // Fallback to FirebaseAuth photoUrl on error
                val authPhotoUrl = auth.currentUser?.photoUrl?.toString() ?: ""
                onComplete(authPhotoUrl)
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Clean up listener to prevent memory leak
        commentsListener?.remove()
        commentsListener = null
    }

    private fun sendComment() {
        val commentText = etComment.text.toString().trim()
        if (commentText.isEmpty()) {
            Snackbar.make(requireView(), "Please enter a comment", Snackbar.LENGTH_SHORT).show()
            return
        }

        val currentPostId = postId ?: return
        val userId = auth.currentUser?.uid ?: run {
            Snackbar.make(requireView(), "User not logged in", Snackbar.LENGTH_SHORT).show()
            return
        }

        val userName = SharedPrefManager.getString("userName")
        
        // Get user profile photo from Firebase
        getUserProfilePhoto(userId) { userProfilePhoto ->
            val comment = SocialComment(
                userId = userId,
                userName = userName,
                userProfilePhoto = userProfilePhoto,
                text = commentText,
                createdAt = Timestamp.now()
            )

            btnSend.isEnabled = false
            repository.addComment(
                postId = currentPostId,
                comment = comment,
                onSuccess = {
                    etComment.setText("")
                    btnSend.isEnabled = true
                },
                onError = { exception ->
                    btnSend.isEnabled = true
                    Snackbar.make(requireView(), "Failed to add comment: ${exception.message}", Snackbar.LENGTH_SHORT)
                        .show()
                }
            )
        }
    }
}

