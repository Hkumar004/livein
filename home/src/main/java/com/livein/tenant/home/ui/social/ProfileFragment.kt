package com.livein.tenant.home.ui.social

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.ui.adapters.GridPostClickListener
import com.livein.tenant.home.ui.adapters.ProfilePostGridAdapter
import com.livein.tenant.home.ui.viewmodels.ProfileViewModel

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val viewModel: ProfileViewModel by viewModels()
    private lateinit var gridAdapter: ProfilePostGridAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyView: View
    private lateinit var errorView: View
    
    // Header UI
    private lateinit var ivProfilePhoto: ImageView
    private lateinit var ivEditPhoto: ImageView
    private lateinit var tvPostsCount: TextView
    private lateinit var tvFollowersCount: TextView
    private lateinit var tvFollowingCount: TextView
    private lateinit var btnEditProfile: MaterialButton
    private lateinit var tvUserName: TextView
    private lateinit var ivEditName: ImageView
    private lateinit var tvBio: TextView
    private lateinit var tvBioPlaceholder: TextView
    private lateinit var ivEditBio: ImageView
    private lateinit var tvSocietyName: TextView
    private lateinit var tvFlatDetails: TextView
    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var tvError: TextView
    private lateinit var btnRetry: MaterialButton

    // Image picker launchers
    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.updateProfilePhoto(it)
        }
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraImageUri != null) {
            viewModel.updateProfilePhoto(cameraImageUri!!)
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            openCamera()
        } else {
            Snackbar.make(requireView(), "Camera permission is required", Snackbar.LENGTH_SHORT).show()
        }
    }

    private var cameraImageUri: Uri? = null

    private val gridPostClickListener = object : GridPostClickListener {
        override fun onPostClick(postId: String) {
            (activity as? AppNavigator)?.navigateTo(Destination.PostDetailFragment(postId))
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        initializeViews(view)
        setupRecyclerView()
        setupClickListeners()
        observeViewModel()
        
        // Load data
        viewModel.loadUserPosts()
    }

    private fun initializeViews(view: View) {
        recyclerView = view.findViewById(R.id.recyclerViewPosts)
        emptyView = view.findViewById(R.id.emptyView)
        errorView = view.findViewById(R.id.errorView)
        
        // Header views
        ivProfilePhoto = view.findViewById(R.id.ivProfilePhoto)
        ivEditPhoto = view.findViewById(R.id.ivEditPhoto)
        tvPostsCount = view.findViewById(R.id.tvPostsCount)
        tvFollowersCount = view.findViewById(R.id.tvFollowersCount)
        tvFollowingCount = view.findViewById(R.id.tvFollowingCount)
        btnEditProfile = view.findViewById(R.id.btnEditProfile)
        tvUserName = view.findViewById(R.id.tvUserName)
        ivEditName = view.findViewById(R.id.ivEditName)
        tvBio = view.findViewById(R.id.tvBio)
        tvBioPlaceholder = view.findViewById(R.id.tvBioPlaceholder)
        ivEditBio = view.findViewById(R.id.ivEditBio)
        tvSocietyName = view.findViewById(R.id.tvSocietyName)
        tvFlatDetails = view.findViewById(R.id.tvFlatDetails)
        swipeRefresh = view.findViewById(R.id.swipeRefresh)
        tvError = view.findViewById(R.id.tvError)
        btnRetry = view.findViewById(R.id.btnRetry)
    }

    private fun setupRecyclerView() {
        gridAdapter = ProfilePostGridAdapter(gridPostClickListener)
        recyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), 3).apply {
                spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                    override fun getSpanSize(position: Int) = 1
                }
            }
            adapter = gridAdapter
        }
    }

    private fun setupClickListeners() {
        // Profile photo click
        ivProfilePhoto.setOnClickListener {
            showProfilePhotoBottomSheet()
        }
        ivEditPhoto.setOnClickListener {
            showProfilePhotoBottomSheet()
        }

        // Edit name
        ivEditName.setOnClickListener {
            val currentName = viewModel.userName.value ?: ""
            val dialog = EditNameDialogFragment.newInstance(currentName)
            dialog.setOnSaveListener(object : EditNameDialogFragment.OnSaveListener {
                override fun onSave(newName: String) {
                    viewModel.updateName(newName)
                }
            })
            dialog.show(parentFragmentManager, "EditNameDialog")
        }

        // Edit bio
        ivEditBio.setOnClickListener {
            val currentBio = viewModel.bio.value ?: ""
            val dialog = EditBioDialogFragment.newInstance(currentBio)
            dialog.setOnSaveListener(object : EditBioDialogFragment.OnSaveListener {
                override fun onSave(newBio: String) {
                    viewModel.updateBio(newBio)
                }
            })
            dialog.show(parentFragmentManager, "EditBioDialog")
        }

        // Edit profile button (currently same as edit name)
        btnEditProfile.setOnClickListener {
            val currentName = viewModel.userName.value ?: ""
            val dialog = EditNameDialogFragment.newInstance(currentName)
            dialog.setOnSaveListener(object : EditNameDialogFragment.OnSaveListener {
                override fun onSave(newName: String) {
                    viewModel.updateName(newName)
                }
            })
            dialog.show(parentFragmentManager, "EditNameDialog")
        }

        // Retry button
        btnRetry.setOnClickListener {
            viewModel.refresh()
        }

        // Pull to refresh
        swipeRefresh.setOnRefreshListener {
            viewModel.refresh()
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
    }

    private fun observeViewModel() {
        // Posts
        viewModel.posts.observe(viewLifecycleOwner) { posts ->
            gridAdapter.submitList(posts)
            tvPostsCount.text = posts.size.toString()
            updateUIState()
        }

        // Loading
        viewModel.loading.observe(viewLifecycleOwner) { loading ->
            swipeRefresh.isRefreshing = loading
            updateUIState()
        }

        // Empty state
        viewModel.empty.observe(viewLifecycleOwner) { isEmpty ->
            updateUIState()
        }

        // Error
        viewModel.error.observe(viewLifecycleOwner) { errorMessage ->
            if (errorMessage != null) {
                tvError.text = errorMessage
                view?.let { Snackbar.make(it, errorMessage, Snackbar.LENGTH_LONG).show() }
                viewModel.clearError()
            }
            updateUIState()
        }

        // User name
        viewModel.userName.observe(viewLifecycleOwner) { name ->
            tvUserName.text = name
        }

        // Profile photo
        viewModel.profilePhoto.observe(viewLifecycleOwner) { photoUrl ->
            if (photoUrl.isNotEmpty()) {
                Glide.with(this)
                    .load(photoUrl)
                    .circleCrop()
                    .placeholder(R.drawable.ic_account_circle)
                    .error(R.drawable.ic_account_circle)
                    .into(ivProfilePhoto)
            } else {
                ivProfilePhoto.setImageResource(R.drawable.ic_account_circle)
            }
        }

        // Bio
        viewModel.bio.observe(viewLifecycleOwner) { bio ->
            if (bio.isNotEmpty()) {
                tvBio.text = bio
                tvBio.visibility = View.VISIBLE
                tvBioPlaceholder.visibility = View.GONE
            } else {
                tvBio.visibility = View.GONE
                tvBioPlaceholder.visibility = View.VISIBLE
            }
        }

        // Society name
        viewModel.societyName.observe(viewLifecycleOwner) { societyName ->
            tvSocietyName.text = societyName
        }

        // Flat details
        viewModel.flatDetails.observe(viewLifecycleOwner) { flatDetails ->
            tvFlatDetails.text = flatDetails
        }

        // Followers/Following (for future use)
        viewModel.followersCount.observe(viewLifecycleOwner) { count ->
            tvFollowersCount.text = count.toString()
        }

        viewModel.followingCount.observe(viewLifecycleOwner) { count ->
            tvFollowingCount.text = count.toString()
        }

        // Photo upload progress
        viewModel.uploadingPhoto.observe(viewLifecycleOwner) { uploading ->
            // Show/hide progress indicator
            if (uploading) {
                // Show progress
            } else {
                // Hide progress
            }
        }

        viewModel.photoUploadProgress.observe(viewLifecycleOwner) { progress ->
            // Update progress indicator
        }
    }

    private fun showProfilePhotoBottomSheet() {
        val bottomSheet = ProfilePhotoBottomSheet()
        bottomSheet.setOnOptionSelectedListener(object : ProfilePhotoBottomSheet.OnOptionSelected {
            override fun onTakePhoto() {
                if (checkCameraPermission()) {
                    openCamera()
                } else {
                    requestCameraPermission()
                }
            }

            override fun onChooseFromGallery() {
                imagePickerLauncher.launch("image/*")
            }

            override fun onRemovePhoto() {
                viewModel.removeProfilePhoto()
            }
        })
        bottomSheet.show(parentFragmentManager, "ProfilePhotoBottomSheet")
    }

    private fun checkCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestCameraPermission() {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun openCamera() {
        try {
            // Create a temporary file for the camera image
            val imageFile = java.io.File(requireContext().cacheDir, "temp_profile_photo_${System.currentTimeMillis()}.jpg")
            cameraImageUri = androidx.core.content.FileProvider.getUriForFile(
                requireContext(),
                "${requireContext().packageName}.fileprovider",
                imageFile
            )
            cameraLauncher.launch(cameraImageUri)
        } catch (e: Exception) {
            Snackbar.make(requireView(), "Failed to open camera: ${e.message}", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun updateUIState() {
        val isLoading = viewModel.loading.value == true
        val hasError = viewModel.error.value != null
        val isEmpty = viewModel.empty.value == true
        val posts = viewModel.posts.value ?: emptyList()

        when {
            hasError -> {
                errorView.visibility = View.VISIBLE
                emptyView.visibility = View.GONE
                recyclerView.visibility = View.GONE
            }
            !isLoading && isEmpty && posts.isEmpty() -> {
                emptyView.visibility = View.VISIBLE
                errorView.visibility = View.GONE
                recyclerView.visibility = View.GONE
            }
            else -> {
                emptyView.visibility = View.GONE
                errorView.visibility = View.GONE
                recyclerView.visibility = if (posts.isNotEmpty()) View.VISIBLE else View.GONE
            }
        }
    }
}
