package com.livein.tenant.ui.createpost

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.snackbar.Snackbar
import com.livein.tenant.core.media.VideoUploadRequest
import com.livein.tenant.service.VideoUploadForegroundService
import com.livein.tenant.ui.createpost.databinding.FragmentCreatePostBinding
import kotlinx.coroutines.launch

/**
 * Fragment for creating posts with media upload.
 * Delegates all upload operations to VideoUploadForegroundService.
 */
class CreatePostFragment : Fragment() {

    private var _binding: FragmentCreatePostBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CreatePostViewModel by viewModels()
    private var selectedVideoUri: Uri? = null

    // Permission launcher for camera
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openVideoRecorder()
        } else {
            Snackbar.make(binding.root, "Camera permission required for video recording", Snackbar.LENGTH_LONG).show()
        }
    }

    // Video picker launcher
    private val videoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            selectedVideoUri = it
            updateVideoPreview(it)
        }
    }

    // Video recording launcher
    private val videoRecorderLauncher = registerForActivityResult(
        ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            // Video was recorded successfully
            // Note: We can't get the URI directly from CaptureVideo, so user needs to select from gallery
            Snackbar.make(binding.root, "Video recorded! Please select it from your gallery to upload.", Snackbar.LENGTH_LONG).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreatePostBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupClickListeners()
        observeViewModel()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun setupClickListeners() {
        // Video selection buttons
        binding.btnSelectVideo.setOnClickListener {
            openVideoPicker()
        }

        binding.btnRecordVideo.setOnClickListener {
            if (checkCameraPermission()) {
                openVideoRecorder()
            } else {
                requestCameraPermission()
            }
        }

        // Create post button
        binding.btnCreatePost.setOnClickListener {
            createPost()
        }

        // Cancel button
        binding.btnCancel.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
    }

    private fun observeViewModel() {
        // Observe user profile data
        viewModel.userProfile.observe(viewLifecycleOwner) { profile ->
            // Pre-fill any UI elements if needed
        }

        // Observe loading state
        viewModel.isLoading.observe(viewLifecycleOwner) { isLoading ->
            binding.btnCreatePost.isEnabled = !isLoading
            binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        }

        // Observe errors
        viewModel.error.observe(viewLifecycleOwner) { error ->
            error?.let {
                Snackbar.make(binding.root, it, Snackbar.LENGTH_LONG).show()
                viewModel.clearError()
            }
        }
    }

    private fun openVideoPicker() {
        videoPickerLauncher.launch("video/*")
    }

    private fun openVideoRecorder() {
        try {
            videoRecorderLauncher.launch(null)
        } catch (e: Exception) {
            Snackbar.make(binding.root, "Unable to open camera: ${e.message}", Snackbar.LENGTH_LONG).show()
        }
    }

    private fun checkCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCameraPermission() {
        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun updateVideoPreview(uri: Uri) {
        // Show video preview
        binding.videoView.visibility = View.VISIBLE
        binding.videoView.setVideoURI(uri)

        // Enable create post button
        binding.btnCreatePost.isEnabled = true
    }

    private fun createPost() {
        val caption = binding.etCaption.text?.toString()?.trim() ?: ""
        val videoUri = selectedVideoUri

        if (videoUri == null) {
            Snackbar.make(binding.root, "Please select a video first", Snackbar.LENGTH_LONG).show()
            return
        }

        // Validate inputs
        if (!viewModel.validatePostData(caption, videoUri)) {
            return
        }

        // Start the upload service
        startVideoUpload(caption, videoUri)

        // Show immediate feedback and navigate back
        Toast.makeText(requireContext(), "Upload started! Check notification for progress.", Toast.LENGTH_LONG).show()
        requireActivity().onBackPressedDispatcher.onBackPressed()
    }

    /**
     * Start the foreground service for video upload.
     */
    private fun startVideoUpload(caption: String, videoUri: Uri) {
        val userProfile = viewModel.userProfile.value
        if (userProfile == null) {
            Snackbar.make(binding.root, "User profile not loaded", Snackbar.LENGTH_LONG).show()
            return
        }

        val uploadRequest = VideoUploadRequest(
            societyId = userProfile.societyId,
            authorId = userProfile.userId,
            authorName = userProfile.name,
            caption = caption,
            videoUri = videoUri
        )

        // Start VideoUploadForegroundService
        val serviceIntent = Intent(requireContext(), VideoUploadForegroundService::class.java).apply {
            action = VideoUploadForegroundService.ACTION_START_UPLOAD
            putExtra(VideoUploadForegroundService.EXTRA_UPLOAD_REQUEST, uploadRequest)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            requireContext().startForegroundService(serviceIntent)
        } else {
            requireContext().startService(serviceIntent)
        }
    }
}
