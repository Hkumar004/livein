package com.livein.tenant.home.ui.fragments

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.snackbar.Snackbar
import com.livein.tenant.core.utils.NameUtils
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.databinding.FragmentNewPostBinding
import com.livein.tenant.home.ui.viewmodels.NewPostViewModel
import kotlinx.coroutines.launch

class NewPostFragment : Fragment() {

    private lateinit var binding: FragmentNewPostBinding
    private val viewModel: NewPostViewModel by viewModels()
    private var selectedImageUri: Uri? = null


    // Register the image picker launcher
    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            Glide.with(this)
                .load(it)
                .into(binding.imgPostPreview)
            binding.cardCancelImgNewPost.visibility = View.VISIBLE
        }
    }

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentNewPostBinding.inflate(inflater, container, false)
        // Retrieve necessary details from SharedPrefManager
        societyId = SharedPrefManager.getString("societyId")
        userId = SharedPrefManager.getString("userId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "Inside NewPostFragment")
        binding.imgBackNewPost.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        binding.textInitialLettersNewPost.text = NameUtils.getInitials(userName)

        binding.imgPostSearch.setOnClickListener {
            pickImageFromGallery()
        }

        binding.cardCancelImgNewPost.setOnClickListener {
            selectedImageUri = null
            Glide.with(this)
                .load(selectedImageUri)
                .into(binding.imgPostPreview)
            binding.cardCancelImgNewPost.visibility = View.GONE

        }

        binding.btnCreatePost.setOnClickListener {
            binding.progressUpload.visibility = View.VISIBLE
            createPost()
        }

        // Observe the create post result
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.createPostResult.collect { resource ->
                when (resource) {
                    is Resource.Loading -> {

                    }
                    is Resource.Success -> {
                        binding.progressUpload.visibility = View.GONE
                        Toast.makeText(requireContext(), "Post created successfully!", Toast.LENGTH_SHORT).show()
                        // Optionally, clear fields or navigate away.
                    }
                    is Resource.Error -> {
                        binding.progressUpload.visibility = View.GONE
                        Toast.makeText(requireContext(), "Failed to create post: ${resource.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun pickImageFromGallery() {
        // Launch the image picker using the new Activity Result API.
        imagePickerLauncher.launch("image/*")
    }

    private fun createPost() {
        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()){
            val description = binding.editTextDescription.text.toString().trim()
            if (description.isEmpty()) {
                Toast.makeText(requireContext(), "Please enter a description", Toast.LENGTH_SHORT).show()
                binding.progressUpload.visibility = View.GONE
                return
            }
            if (selectedImageUri == null) {
                Toast.makeText(requireContext(), "Please select an image", Toast.LENGTH_SHORT).show()
                binding.progressUpload.visibility = View.GONE
                return
            }

            viewModel.createPost(societyId, userId, userName, flatDetails, description, selectedImageUri!!)
        }else{
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

    }

    companion object {
        private const val TAG = "NewPostFragment"
        fun newInstance(): NewPostFragment = NewPostFragment()
    }
}
