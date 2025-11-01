package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.R
import com.livein.tenant.shops.databinding.FragmentEditShopBinding
import com.livein.tenant.shops.ui.viewmodels.EditShopViewModel
import kotlinx.coroutines.launch

class EditShopFragment : Fragment() {

    private var _binding: FragmentEditShopBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    private var selectedImageUri: Uri? = null

    private val viewModel: EditShopViewModel by activityViewModels()

    private val imagePickerLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            loadImagePreview(it)
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditShopBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupClickListeners()
        observeViewModel()
    }

    private fun setupUI() {
        // Fetch shop details for current user
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            viewModel.fetchShopDetails(currentUser.uid)
        }
    }

    private fun setupClickListeners() {
        binding.imgBackEditShop.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }

        binding.imgShopPreview.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }

        binding.cardCancelShopImg.setOnClickListener {
            clearImageSelection()
        }

        binding.btnSaveShop.setOnClickListener {
            val shopName = binding.editTextShopName.text.toString()
            val location = binding.editTextShopLocation.text.toString()
            val phoneNumber = binding.editTextPhoneNumber.text.toString()

            val shopResource = viewModel.shopDetails.value
            if (shopResource is Resource.Success) {
                viewModel.updateShop(
                    shopId = shopResource.data.shopId,
                    shopName = shopName,
                    location = location,
                    phoneNumber = phoneNumber,
                    imageUri = selectedImageUri
                )
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    // Observe shop details
                    viewModel.shopDetails.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressEditShop.visibility = View.VISIBLE
                            }
                            is Resource.Success -> {
                                binding.progressEditShop.visibility = View.GONE
                                val shop = resource.data
                                
                                // Pre-fill fields
                                binding.editTextShopName.setText(shop.shopName)
                                binding.editTextShopLocation.setText(shop.location)
                                binding.editTextPhoneNumber.setText(shop.phoneNumber)

                                // Load existing image
                                if (shop.shopImage.isNotEmpty()) {
                                    Glide.with(requireContext())
                                        .load(shop.shopImage)
                                        .placeholder(R.drawable.ic_add)
                                        .error(R.drawable.ic_add)
                                        .into(binding.imgShopPreview)
                                    binding.textSelectShopImage.visibility = View.GONE
                                    binding.cardCancelShopImg.visibility = View.VISIBLE
                                }
                            }
                            is Resource.Error -> {
                                binding.progressEditShop.visibility = View.GONE
                                Toast.makeText(requireContext(), "Error loading shop: ${resource.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    // Observe update results
                    viewModel.updateResult.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressEditShop.visibility = View.VISIBLE
                                binding.btnSaveShop.isEnabled = false
                            }
                            is Resource.Success -> {
                                binding.progressEditShop.visibility = View.GONE
                                binding.btnSaveShop.isEnabled = true
                                
                                // Only show success message and navigate if not initial state
                                if (!viewModel.isInitialState()) {
                                    Toast.makeText(requireContext(), "Shop updated successfully!", Toast.LENGTH_LONG).show()
                                    navigator?.navigateTo(Destination.HomeFragment)
                                }
                            }
                            is Resource.Error -> {
                                binding.progressEditShop.visibility = View.GONE
                                binding.btnSaveShop.isEnabled = true
                                Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadImagePreview(uri: Uri) {
        Glide.with(this)
            .load(uri)
            .into(binding.imgShopPreview)
        
        binding.textSelectShopImage.visibility = View.GONE
        binding.cardCancelShopImg.visibility = View.VISIBLE
    }

    private fun clearImageSelection() {
        selectedImageUri = null
        binding.imgShopPreview.setImageResource(R.drawable.ic_add)
        binding.textSelectShopImage.visibility = View.VISIBLE
        binding.cardCancelShopImg.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
