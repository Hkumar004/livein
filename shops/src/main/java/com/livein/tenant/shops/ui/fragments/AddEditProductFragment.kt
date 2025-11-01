package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.R
import com.livein.tenant.shops.databinding.FragmentAddEditProductBinding
import com.livein.tenant.shops.ui.viewmodels.AddEditProductViewModel
import kotlinx.coroutines.launch

class AddEditProductFragment : Fragment() {

    private var _binding: FragmentAddEditProductBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    private var selectedImageUri: Uri? = null

    // Use the default delegate (no inline factory)
    private val viewModel: AddEditProductViewModel by viewModels()

    // Navigation arguments
    private val shopId: String by lazy { arguments?.getString("shopId") ?: "" }
    private val productId: String? by lazy { arguments?.getString("productId") }

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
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
        _binding = FragmentAddEditProductBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupClickListeners()
        observeViewModel()
    }

    private fun setupUI() {
        val isEditMode = productId != null

        // Set title based on mode
        binding.textTitleAddEditProduct.text = if (isEditMode) "Edit Product" else "Add Product"
        binding.btnSaveProduct.text = if (isEditMode) "Update Product" else "Add Product"

        // If editing, fetch product details
        if (isEditMode && productId != null) {
            viewModel.fetchProductDetails(shopId, productId!!)
        }
    }

    private fun setupClickListeners() {
        binding.imgBackAddEditProduct.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }

        binding.cardImagePreview.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }

        binding.imgCancel.setOnClickListener {
            clearImageSelection()
        }

        binding.btnSaveProduct.setOnClickListener {
            val name = binding.editTextProductName.text.toString()
            val description = binding.editTextProductDescription.text.toString()
            val price = binding.editTextProductPrice.text.toString()

            val existingProduct = if (productId != null) {
                val productResource = viewModel.productDetails.value
                if (productResource is Resource.Success) productResource.data else null
            } else null

            viewModel.saveProduct(
                shopId = shopId,
                existingProduct = existingProduct,
                name = name,
                description = description,
                price = price,
                imageUri = selectedImageUri
            )
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    // Observe product details for edit mode
                    viewModel.productDetails.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                // Show loading state if needed
                            }
                            is Resource.Success -> {
                                val product = resource.data
                                // Pre-fill fields
                                binding.editTextProductName.setText(product.productName)
                                binding.editTextProductDescription.setText(product.description)
                                binding.editTextProductPrice.setText(product.price.toString())

                                // Load existing image
                                if (product.productImage.isNotEmpty()) {
                                    Glide.with(requireContext())
                                        .load(product.productImage)
                                        .placeholder(R.drawable.ic_add)
                                        .error(R.drawable.ic_add)
                                        .into(binding.imgProductPreview)
                                    binding.textSelectImage.visibility = View.GONE
                                    binding.cardCancelImg.visibility = View.VISIBLE
                                }
                            }
                            is Resource.Error -> {
                                Toast.makeText(requireContext(), "Error loading product: ${resource.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    // Observe save results
                    viewModel.saveResult.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressAddEditProduct.visibility = View.VISIBLE
                                binding.btnSaveProduct.isEnabled = false
                            }

                            is Resource.Success -> {
                                binding.progressAddEditProduct.visibility = View.GONE
                                binding.btnSaveProduct.isEnabled = true
                                
                                // Only show success message and navigate if not initial state
                                if (!viewModel.isInitialState()) {
                                    val message = if (productId != null) "Product updated successfully!" else "Product added successfully!"
                                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
                                    
                                    // Navigate back to shop details
                                    navigator?.navigateTo(Destination.HomeFragment)
                                }
                            }

                            is Resource.Error -> {
                                binding.progressAddEditProduct.visibility = View.GONE
                                binding.btnSaveProduct.isEnabled = true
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
            .into(binding.imgProductPreview)
        
        binding.textSelectImage.visibility = View.GONE
        binding.cardCancelImg.visibility = View.VISIBLE
    }

    private fun clearImageSelection() {
        selectedImageUri = null
        binding.imgProductPreview.setImageResource(R.drawable.ic_add)
        binding.textSelectImage.visibility = View.VISIBLE
        binding.cardCancelImg.visibility = View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
