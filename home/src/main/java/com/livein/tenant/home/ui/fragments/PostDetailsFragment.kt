package com.livein.tenant.home.ui.fragments

import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.NameUtils
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.databinding.FragmentPostDetailsBinding
import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.ui.viewmodels.PostDetailsViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PostDetailsFragment : Fragment() {

    private lateinit var binding: FragmentPostDetailsBinding
    private val viewModel: PostDetailsViewModel by viewModels()

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String
    private lateinit var postId: String

    override fun onCreateView(
        inflater: android.view.LayoutInflater,
        container: android.view.ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        binding = FragmentPostDetailsBinding.inflate(inflater, container, false)
        // Retrieve necessary details from SharedPrefManager
        societyId = SharedPrefManager.getString("societyId")
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        postId = SharedPrefManager.getString("postId")
        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Fetch post details from the ViewModel.
        viewModel.fetchPostDetails(societyId, postId)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.postDetails.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading state.
                        }

                        is Resource.Success -> {
                            setupPostViews(resource.data)
                        }

                        is Resource.Error -> {
                            Toast.makeText(
                                requireContext(),
                                "Error: ${resource.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }

        binding.imgSendComment.setOnClickListener {
            addComment()
        }
    }

    private fun setupPostViews(post: Post) {
        binding.textCreaterName.text = post.name
        binding.textDescriptionPostdetails.text = post.description
        binding.textDateAndTimePostDetails.text = post.time
        binding.textCreaterFlatdetails.text = post.flatDetails  // Assuming this is intended.
        Glide.with(requireContext())
            .load(post.imageUrl)
            .into(binding.imgPostDetails)

        // Convert the map of comments to a list and pass it to the RecyclerView setup function.
        setupCommentsRecyclerView(post.comments.values.toList())
    }

    private fun setupCommentsRecyclerView(comments: List<Comment>) {
        val recyclerView = binding.rvCommentsPostDetails
        recyclerView.layoutManager =
            androidx.recyclerview.widget.LinearLayoutManager(requireContext())
        val adapter = com.livein.tenant.shared.adapters.GenericAdapter<Comment>(
            context = requireContext(),
            layoutResId = R.layout.item_rv_comment,
            onBind = { view, comment, _ ->
                val textName = view.findViewById<TextView>(R.id.text_name_comment)
                val textFlatDetails =
                    view.findViewById<TextView>(R.id.text_flatdetails_comment)
                val textDateAndTime =
                    view.findViewById<TextView>(R.id.text_date_and_time_comment)
                val textCommentRv = view.findViewById<TextView>(R.id.text_comment_rv)
                val textInitialsComment =
                    view.findViewById<TextView>(R.id.text_initial_letters_comment)

                textInitialsComment.text = NameUtils.getInitials(comment.name)
                textName.text = comment.name
                textDateAndTime.text = comment.time
                textFlatDetails.text = comment.flatDetails
                textCommentRv.text = comment.commentText
            },
            onItemClick = { /* Handle comment click if needed */ }
        )
        adapter.data = comments
        recyclerView.adapter = adapter
    }

    private fun addComment() {
        val commentText = binding.editTextAddComment.text.toString().trim()
        if (commentText.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter a comment", Toast.LENGTH_SHORT).show()
            return
        }
        // Prepare date and time strings.
        val currentTimeMillis = System.currentTimeMillis()
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val timeFormat = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val currentDate = dateFormat.format(Date(currentTimeMillis))
        val currentTime = timeFormat.format(Date(currentTimeMillis))

        // Create a new Comment object.
        val comment = Comment(
            commentId = "",  // The repository will generate a unique ID.
            commentText = commentText,
            date = currentDate,
            time = currentTime,
            name = userName,
            flatDetails = flatDetails
        )

        viewModel.addComment(societyId, postId, comment) { success ->
            if (success) {
                Toast.makeText(requireContext(), "Comment added", Toast.LENGTH_SHORT).show()
                binding.editTextAddComment.setText("")
            } else {
                Toast.makeText(requireContext(), "Failed to add comment", Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val TAG = "PostDetailsFragment"
        fun newInstance(): PostDetailsFragment = PostDetailsFragment()
    }
}
