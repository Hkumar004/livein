package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.databinding.FragmentShopDetailsOwnerBinding
import com.livein.tenant.shops.ui.adapters.OwnerProductAdapter
import com.livein.tenant.shops.ui.viewmodels.ShopDetailsOwnerViewModel
import kotlinx.coroutines.launch

class ShopDetailsOwnerFragment : Fragment() {

    private var _binding: FragmentShopDetailsOwnerBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null

    // Use the default delegate (no inline factory)
    private val viewModel: ShopDetailsOwnerViewModel by viewModels()

    private lateinit var ownerProductAdapter: OwnerProductAdapter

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
        _binding = FragmentShopDetailsOwnerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupClickListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        ownerProductAdapter = OwnerProductAdapter(
            onEditClick = { product ->
                // Navigate to edit product screen
                val shopResource = viewModel.shopDetails.value
                if (shopResource is Resource.Success) {
                    navigator?.navigateTo(Destination.AddEditProduct(shopResource.data.shopId, product.productId))
                }
            },
            onDeleteClick = { product ->
                showDeleteConfirmationDialog(product)
            }
        )

        binding.recyclerViewProducts.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = ownerProductAdapter
        }
    }

    private fun setupClickListeners() {
        binding.imgBackShopDetails.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }

        binding.fabAddProduct.setOnClickListener {
            val shopResource = viewModel.shopDetails.value
            if (shopResource is Resource.Success) {
                val shop = shopResource.data
                if (shop.status == "approved") {
                    navigator?.navigateTo(Destination.AddEditProduct(shop.shopId, null))
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Your shop must be approved before you can add products",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        binding.btnViewOrders.setOnClickListener {
            val shopResource = viewModel.shopDetails.value
            if (shopResource is Resource.Success) {
                navigator?.navigateTo(Destination.ShopOrders(shopResource.data.shopId))
            } else {
                Toast.makeText(requireContext(), "Shop information not available", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnDeleteShop.setOnClickListener {
            showDeleteShopConfirmationDialog()
        }
    }

    private fun observeViewModel() {
        // Observe shop details
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.shopDetails.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.progressShopDetails.visibility = View.VISIBLE
                            binding.contentShopDetails.visibility = View.GONE
                        }

                        is Resource.Success -> {
                            binding.progressShopDetails.visibility = View.GONE
                            binding.contentShopDetails.visibility = View.VISIBLE
                            
                            val shop = resource.data
                            binding.textShopName.text = shop.shopName
                            binding.textShopLocation.text = shop.location
                            
                            // Update shop status badge and warning card
                            updateShopStatus(shop.status)
                            
                            // Load shop image
                            if (shop.shopImage.isNotEmpty()) {
                                Glide.with(requireContext())
                                    .load(shop.shopImage)
                                    .placeholder(R.drawable.ic_add)
                                    .error(R.drawable.ic_add)
                                    .into(binding.imgShopImage)
                            } else {
                                binding.imgShopImage.setImageResource(R.drawable.ic_add)
                            }
                        }

                        is Resource.Error -> {
                            binding.progressShopDetails.visibility = View.GONE
                            binding.contentShopDetails.visibility = View.GONE
                            binding.textErrorShopDetails.visibility = View.VISIBLE
                            binding.textErrorShopDetails.text = "Error: ${resource.message}"
                        }
                    }
                }
            }
        }

        // Observe products list
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.products.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.progressProducts.visibility = View.VISIBLE
                            binding.recyclerViewProducts.visibility = View.GONE
                            binding.textEmptyProducts.visibility = View.GONE
                        }

                        is Resource.Success -> {
                            binding.progressProducts.visibility = View.GONE
                            if (resource.data.isEmpty()) {
                                binding.recyclerViewProducts.visibility = View.GONE
                                binding.textEmptyProducts.visibility = View.VISIBLE
                                binding.textEmptyProducts.text = "No products added yet. Tap + to add your first product!"
                            } else {
                                binding.recyclerViewProducts.visibility = View.VISIBLE
                                binding.textEmptyProducts.visibility = View.GONE
                                ownerProductAdapter.submitList(resource.data)
                            }
                        }

                        is Resource.Error -> {
                            binding.progressProducts.visibility = View.GONE
                            binding.recyclerViewProducts.visibility = View.GONE
                            binding.textEmptyProducts.visibility = View.VISIBLE
                            binding.textEmptyProducts.text = "Error: ${resource.message}"
                        }
                    }
                }
            }
        }

        // Observe delete results
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.deleteResult.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Show loading state if needed
                        }

                        is Resource.Success -> {
                            Toast.makeText(requireContext(), "Product deleted successfully", Toast.LENGTH_SHORT).show()
                        }

                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }

        // Observe delete shop results
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.deleteShopResult.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.progressShopDetails.visibility = View.VISIBLE
                        }

                        is Resource.Success -> {
                            binding.progressShopDetails.visibility = View.GONE
                            Toast.makeText(requireContext(), "Shop deleted successfully", Toast.LENGTH_SHORT).show()
                            // Navigate back to explore shops
                            navigator?.navigateTo(Destination.ExploreShops)
                        }

                        is Resource.Error -> {
                            binding.progressShopDetails.visibility = View.GONE
                            Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_LONG).show()
                        }

                        null -> {
                            // Initial state, do nothing
                        }
                    }
                }
            }
        }
    }

    private fun updateShopStatus(status: String) {
        when (status.lowercase()) {
            "pending" -> {
                // Show pending status badge
                binding.textShopStatus.text = "Pending Approval"
                binding.textShopStatus.setBackgroundColor(resources.getColor(android.R.color.holo_orange_dark, null))
                binding.textShopStatus.visibility = View.VISIBLE
                
                // Show warning card
                binding.cardApprovalWarning.visibility = View.VISIBLE
                binding.textApprovalMessage.text = 
                    "Your shop is awaiting admin approval. You cannot add products or receive orders until your shop is approved."
                
                // Disable add product button (visual feedback)
                binding.fabAddProduct.alpha = 0.5f
            }
            "approved" -> {
                // Show approved status badge
                binding.textShopStatus.text = "Approved"
                binding.textShopStatus.setBackgroundColor(resources.getColor(android.R.color.holo_green_dark, null))
                binding.textShopStatus.visibility = View.VISIBLE
                
                // Hide warning card
                binding.cardApprovalWarning.visibility = View.GONE
                
                // Enable add product button
                binding.fabAddProduct.alpha = 1.0f
            }
            "rejected" -> {
                // Show rejected status badge
                binding.textShopStatus.text = "Rejected"
                binding.textShopStatus.setBackgroundColor(resources.getColor(android.R.color.holo_red_dark, null))
                binding.textShopStatus.visibility = View.VISIBLE
                
                // Show warning card with rejection message
                binding.cardApprovalWarning.visibility = View.VISIBLE
                binding.textApprovalMessage.text = 
                    "Your shop has been rejected by the admin. Please contact your society administrator for more information."
                
                // Disable add product button
                binding.fabAddProduct.alpha = 0.5f
            }
            else -> {
                // Hide status badge for unknown status
                binding.textShopStatus.visibility = View.GONE
                binding.cardApprovalWarning.visibility = View.GONE
                binding.fabAddProduct.alpha = 1.0f
            }
        }
    }

    private fun showDeleteConfirmationDialog(product: Product) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Product")
            .setMessage("Are you sure you want to delete '${product.productName}'? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteProduct(product)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteShopConfirmationDialog() {
        val shopResource = viewModel.shopDetails.value
        if (shopResource is Resource.Success) {
            AlertDialog.Builder(requireContext())
                .setTitle("Delete Shop")
                .setMessage(
                    "Are you sure you want to delete '${shopResource.data.shopName}'?\n\n" +
                    "⚠️ WARNING: This will permanently delete:\n" +
                    "• Your shop\n" +
                    "• All products\n" +
                    "• All orders\n" +
                    "• All associated images\n\n" +
                    "This action CANNOT be undone!"
                )
                .setPositiveButton("Delete Permanently") { _, _ ->
                    viewModel.deleteShop()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
