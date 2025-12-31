package com.livein.tenant.home.ui.social

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.SpannableString
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.home.R
import com.livein.tenant.home.ui.adapters.MediaPreviewAdapter
import com.livein.tenant.home.ui.viewmodels.CreatePostViewModel

class CreatePostFragment : Fragment(R.layout.fragment_create_post) {

    private val viewModel: CreatePostViewModel by viewModels()
    private var navigator: AppNavigator? = null
    private lateinit var mediaAdapter: MediaPreviewAdapter

    private lateinit var etCaption: com.google.android.material.textfield.TextInputEditText
    private lateinit var tvHashtags: android.widget.TextView
    private lateinit var rvMediaPreview: RecyclerView
    private lateinit var btnPickMedia: Button
    private lateinit var btnPost: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var root: View

    private var authorName: String = ""

    override fun onAttach(context: android.content.Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        root = view.findViewById(R.id.createPostRoot)
        etCaption = view.findViewById(R.id.etCaption)
        tvHashtags = view.findViewById(R.id.tvHashtags)
        rvMediaPreview = view.findViewById(R.id.rvMediaPreview)
        btnPickMedia = view.findViewById(R.id.btnPickMedia)
        btnPost = view.findViewById(R.id.btnPost)
        progressBar = view.findViewById(R.id.progressBar)

        setupRecyclerView()
        observeViewModel()
        setupClickListeners()
        setupHashtagHighlighting()
        loadAuthorName()
    }
    
    private fun setupHashtagHighlighting() {
        etCaption.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString() ?: ""
                val hashtags = extractHashtags(text)
                
                if (hashtags.isNotEmpty()) {
                    tvHashtags.visibility = View.VISIBLE
                    tvHashtags.text = "Hashtags: ${hashtags.joinToString(", ")}"
                } else {
                    tvHashtags.visibility = View.GONE
                }
            }
        })
    }
    
    private fun extractHashtags(text: String): List<String> {
        return Regex("#(\\w+)")
            .findAll(text)
            .map { it.value }
            .distinct()
            .toList()
    }

    // Media Picker

    private val mediaPicker =
        registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->

            if (uris.isEmpty()) return@registerForActivityResult

            // REQUIRED for Firebase / Glide stability
            val resolver = requireContext().contentResolver
            uris.forEach {
                resolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val isVideo = resolver.getType(uris[0])?.startsWith("video") == true

            if (isVideo && uris.size > 1) {
                toast("Only one video allowed")
                return@registerForActivityResult
            }

            viewModel.setLocalMedia(uris, isVideo)
        }


    private fun setupRecyclerView() {
        mediaAdapter = MediaPreviewAdapter { position ->
            // Remove media at position
            val currentMedia = viewModel.localMedia.value?.toMutableList() ?: mutableListOf()
            if (position in currentMedia.indices) {
                currentMedia.removeAt(position)
                if (currentMedia.isEmpty()) {
                    // Clear media if list is empty
                    viewModel.setLocalMedia(emptyList(), false)
                } else {
                    // Determine if remaining media contains video
                    val hasVideo = currentMedia.any { it.type == com.livein.tenant.home.data.model.MediaType.VIDEO }
                    viewModel.setLocalMedia(
                        currentMedia.map { it.uri },
                        hasVideo
                    )
                }
            }
        }
        rvMediaPreview.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        rvMediaPreview.adapter = mediaAdapter
    }

    private fun observeViewModel() {

        viewModel.localMedia.observe(viewLifecycleOwner) { media ->
            rvMediaPreview.visibility =
                if (media.isEmpty()) View.GONE else View.VISIBLE
            mediaAdapter.submitList(media)
        }

        viewModel.posting.observe(viewLifecycleOwner) { posting ->
            progressBar.visibility = if (posting) View.VISIBLE else View.GONE
            btnPost.isEnabled = !posting
            btnPickMedia.isEnabled = !posting
            root.alpha = if (posting) 0.6f else 1f
        }

        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                toast(it)
                viewModel.clearError()
            }
        }

        viewModel.postCreated.observe(viewLifecycleOwner) {
            // Post created successfully - navigation already happened
            // This observer is kept for any cleanup if needed
        }
    }

    private fun setupClickListeners() {

        btnPickMedia.setOnClickListener {
            mediaPicker.launch(arrayOf("image/*", "video/*"))
        }

        btnPost.setOnClickListener {
            val caption = etCaption.text.toString().trim()

            if (caption.isBlank() && viewModel.localMedia.value.isNullOrEmpty()) {
                toast("Post cannot be empty")
                return@setOnClickListener
            }

            if (authorName.isBlank()) {
                toast("User data not loaded yet")
                return@setOnClickListener
            }

            // Start post creation (upload happens in background)
            viewModel.createPost(
                caption = caption,
                authorName = authorName
            )
            
            // Navigate immediately to home page
            // Upload will continue in background and progress shown in MainActivity
            navigator?.navigateTo(Destination.SocialFeedFragment)
        }
    }

    private fun loadAuthorName() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        FirebaseDatabase.getInstance()
            .getReference("users")
            .child(uid)
            .child("name")
            .get()
            .addOnSuccessListener {
                authorName = it.getValue(String::class.java).orEmpty()
            }
            .addOnFailureListener {
                toast("Failed to load user data")
            }
    }

    private fun toast(msg: String) {
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
    }
}
