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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.recyclerview.widget.LinearLayoutManager
import com.livein.tenant.shops.ui.adapters.AddEditVariantAdapter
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

        // Fetch shop details to determine catalog type
        viewModel.fetchShopDetails(shopId)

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

        // Add Variant button (simple dialog for name + price + availability)
        binding.btnAddVariant.setOnClickListener {
            val context = requireContext()
            val inflater = LayoutInflater.from(context)
            val dialogView = inflater.inflate(R.layout.dialog_add_variant, null)
            val nameInput = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.input_variant_name)
            val priceInput = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.input_variant_price)
            val availabilitySwitch = dialogView.findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switch_availability)
            val availabilityIcon = dialogView.findViewById<android.widget.ImageView>(R.id.icon_availability)
            
            // Update icon based on switch state
            availabilitySwitch.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    availabilityIcon.setImageResource(android.R.drawable.ic_menu_edit)
                    availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_green_dark))
                } else {
                    availabilityIcon.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                    availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_red_dark))
                }
            }
            // Set initial icon state
            availabilityIcon.setImageResource(android.R.drawable.ic_menu_edit)
            availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_green_dark))
            
            MaterialAlertDialogBuilder(context)
                .setTitle("Add Variant")
                .setView(dialogView)
                .setPositiveButton("Add") { _, _ ->
                    val vName = nameInput.text?.toString()?.trim().orEmpty()
                    val vPriceStr = priceInput.text?.toString()?.trim().orEmpty()
                    val vPrice = vPriceStr.toDoubleOrNull() ?: 0.0
                    val isAvailable = availabilitySwitch.isChecked
                    if (vName.isEmpty() || vPrice <= 0) {
                        Toast.makeText(context, "Enter valid name and price", Toast.LENGTH_SHORT).show()
                    } else {
                        viewModel.addVariantDraft(vName, vPrice, isAvailable)
                        Toast.makeText(context, "Variant added", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        binding.btnSaveProduct.setOnClickListener {
            val name = binding.editTextProductName.text.toString()
            val description = binding.editTextProductDescription.text.toString()
            val category = binding.editTextProductCategory.text.toString().trim() // Optional category

            val existingProduct = if (productId != null) {
                val productResource = viewModel.productDetails.value
                if (productResource is Resource.Success) productResource.data else null
            } else null

            viewModel.saveProduct(
                shopId = shopId,
                existingProduct = existingProduct,
                name = name,
                description = description,
                price = "", // Price is no longer stored on Product, only on variants
                imageUri = selectedImageUri,
                category = category
            )
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                // Setup variants RecyclerView and adapter once
                val variantsAdapter = AddEditVariantAdapter(
                    items = emptyList(),
                    onEdit = { index, item ->
                        showEditVariantDialog(index, item.name, item.price, item.isAvailable)
                    },
                    onDelete = { index, _ ->
                        viewModel.removeVariantDraft(index)
                    }
                )
                binding.recyclerVariants.layoutManager = LinearLayoutManager(requireContext())
                binding.recyclerVariants.adapter = variantsAdapter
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
                                binding.editTextProductCategory.setText(product.category) // Pre-fill category
                                // Price is no longer on Product - it's on variants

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
                    // Observe shop details to check catalog type and customize UI accordingly
                    viewModel.shopDetails.collect { shopResource ->
                        if (shopResource is Resource.Success) {
                            val catalogType = shopResource.data.catalogType
                            val productModel = viewModel.getProductModelForCatalogType(catalogType)
                            
                            // For SERVICE (Iron Clothes), redirect to ServiceMenuFragment
                            if (productModel == "SERVICE" && productId == null) {
                                Toast.makeText(requireContext(), "Please use 'Edit Service Menu' button for Iron Clothes", Toast.LENGTH_LONG).show()
                                navigator?.navigateTo(Destination.HomeFragment)
                                return@collect
                            }
                            // For CLASSIFIED, redirect to CreateListingFragment
                            else if (productModel == "CLASSIFIED" && productId == null) {
                                Toast.makeText(requireContext(), "Please use 'Create New Listing' for classifieds", Toast.LENGTH_LONG).show()
                                navigator?.navigateTo(Destination.HomeFragment)
                                return@collect
                            }
                            // For E_COMMERCE, hide price field and show variant management UI
                            else if (productModel == "E_COMMERCE") {
                                // Hide price field - price is now on variants
                                binding.textInputLayoutProductPrice.visibility = View.GONE
                                // Show variant management section
                                binding.cardVariantsSection.visibility = View.VISIBLE
                                // If editing, load existing variants into drafts
                                if (productId != null) {
                                    viewModel.loadVariantsForEdit(productId!!)
                                }
                            } else {
                                // For other models, hide variants section
                                binding.cardVariantsSection.visibility = View.GONE
                            }
                        }
                    }
                }

                launch {
                    // Observe variant drafts to update UI
                    viewModel.variantsDraft.collect { variants ->
                        val count = variants.size
                        binding.textVariantsCount.text = if (count > 0) {
                            "$count variant${if (count > 1) "s" else ""} added"
                        } else {
                            "No variants added yet"
                        }
                        variantsAdapter.submitList(variants)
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

    private fun showEditVariantDialog(index: Int, currentName: String, currentPrice: Double, currentIsAvailable: Boolean = true) {
        val context = requireContext()
        val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_add_variant, null)
        val nameInput = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.input_variant_name)
        val priceInput = dialogView.findViewById<com.google.android.material.textfield.TextInputEditText>(R.id.input_variant_price)
        val availabilitySwitch = dialogView.findViewById<com.google.android.material.switchmaterial.SwitchMaterial>(R.id.switch_availability)
        val availabilityIcon = dialogView.findViewById<android.widget.ImageView>(R.id.icon_availability)
        
        nameInput.setText(currentName)
        priceInput.setText(String.format("%.2f", currentPrice))
        availabilitySwitch.isChecked = currentIsAvailable
        
        // Update icon based on switch state
        availabilitySwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                availabilityIcon.setImageResource(android.R.drawable.ic_menu_edit)
                availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_green_dark))
            } else {
                availabilityIcon.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_red_dark))
            }
        }
        // Set initial icon state
        if (currentIsAvailable) {
            availabilityIcon.setImageResource(android.R.drawable.ic_menu_edit)
            availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_green_dark))
        } else {
            availabilityIcon.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            availabilityIcon.setColorFilter(context.getColor(android.R.color.holo_red_dark))
        }
        
        MaterialAlertDialogBuilder(context)
            .setTitle("Edit Variant")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val vName = nameInput.text?.toString()?.trim().orEmpty()
                val vPriceStr = priceInput.text?.toString()?.trim().orEmpty()
                val vPrice = vPriceStr.toDoubleOrNull() ?: 0.0
                val isAvailable = availabilitySwitch.isChecked
                if (vName.isEmpty() || vPrice <= 0) {
                    Toast.makeText(context, "Enter valid name and price", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.updateVariantDraft(index, vName, vPrice, isAvailable)
                    Toast.makeText(context, "Variant updated", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
