package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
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
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.databinding.FragmentProductListBinding
import com.livein.tenant.shops.ui.adapters.ProductListAdapter
import com.livein.tenant.shops.ui.viewmodels.ProductListViewModel
import kotlinx.coroutines.launch

class ProductListFragment : Fragment() {

    private var _binding: FragmentProductListBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProductListViewModel by viewModels()
    private var navigator: AppNavigator? = null
    private val shopId: String by lazy { arguments?.getString("shopId") ?: "" }
    private lateinit var productAdapter: ProductListAdapter

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProductListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeViewModel()
        setupListeners()
    }

    private fun setupRecyclerView() {
        productAdapter = ProductListAdapter(
            onProductClick = { product ->
                navigator?.navigateTo(Destination.ProductDetails(shopId, product.productId))
            },
            onAddClick = { product ->
                // Navigate to product details screen to see detailed options and order
                navigator?.navigateTo(Destination.ProductDetails(shopId, product.productId))
            },
            isShopOwner = viewModel.isShopOwner
        )
        binding.productsRecyclerView.apply {
            layoutManager = androidx.recyclerview.widget.GridLayoutManager(requireContext(), 2)
            adapter = productAdapter
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.shop.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.shopHeaderCard.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.shopHeaderCard.visibility = View.VISIBLE
                                binding.productsSectionTitle.visibility = View.VISIBLE
                                val shop = resource.data
                                binding.shopNameTextView.text = shop.shopName
                                binding.shopLocationTextView.text = shop.location
                                Glide.with(requireContext())
                                    .load(shop.shopImage)
                                    .placeholder(com.livein.tenant.shops.R.drawable.ic_add)
                                    .error(com.livein.tenant.shops.R.drawable.ic_add)
                                    .centerCrop()
                                    .into(binding.shopImageView)
                                
                                // Show Add Product FAB, View Orders button, Edit Shop button, and Delete Shop button only for shop owners
                                binding.fabAddProduct.visibility = if (viewModel.isShopOwner) View.VISIBLE else View.GONE
                                binding.btnViewOrders.visibility = if (viewModel.isShopOwner) View.VISIBLE else View.GONE
                                binding.btnEditShop.visibility = if (viewModel.isShopOwner) View.VISIBLE else View.GONE
                                binding.btnDeleteShop.visibility = if (viewModel.isShopOwner) View.VISIBLE else View.GONE
                                
                                // Update adapter to hide ADD button for shop owners
                                productAdapter.updateShopOwnerStatus(viewModel.isShopOwner)
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.shopHeaderCard.visibility = View.GONE
                                Toast.makeText(requireContext(), resource.message ?: "Error loading shop", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    viewModel.products.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.productsRecyclerView.visibility = View.GONE
                                binding.emptyProductsMessage.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                if (resource.data.isEmpty()) {
                                    binding.productsRecyclerView.visibility = View.GONE
                                    binding.emptyProductsMessage.visibility = View.VISIBLE
                                } else {
                                    binding.productsRecyclerView.visibility = View.VISIBLE
                                    binding.emptyProductsMessage.visibility = View.GONE
                                    productAdapter.submitList(resource.data)
                                }
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.productsRecyclerView.visibility = View.GONE
                                binding.emptyProductsMessage.visibility = View.VISIBLE
                                binding.emptyProductsMessage.text = resource.message ?: "Error loading products."
                                Toast.makeText(requireContext(), resource.message ?: "Error loading products", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                // Observe delete shop results
                launch {
                    viewModel.deleteShopResult.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(requireContext(), "Shop deleted successfully", Toast.LENGTH_SHORT).show()
                                // Navigate back to explore shops
                                navigator?.navigateTo(Destination.HomeFragment)
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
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
    }

    private fun setupListeners() {
        binding.imgBack.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }
        
        binding.fabAddProduct.setOnClickListener {
            navigator?.navigateTo(Destination.AddEditProduct(shopId, null))
        }
        
        binding.btnViewOrders.setOnClickListener {
            navigator?.navigateTo(Destination.ShopOrders(shopId))
        }
        
        binding.btnEditShop.setOnClickListener {
            navigator?.navigateTo(Destination.EditShop)
        }
        
        binding.btnDeleteShop.setOnClickListener {
            showDeleteShopConfirmationDialog()
        }
    }

    private fun showDeleteShopConfirmationDialog() {
        val shopResource = viewModel.shop.value
        if (shopResource is Resource.Success) {
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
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
