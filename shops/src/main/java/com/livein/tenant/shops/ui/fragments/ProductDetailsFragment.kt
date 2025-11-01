package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.bumptech.glide.Glide
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.databinding.FragmentProductDetailsBinding
import com.livein.tenant.shops.ui.viewmodels.ProductDetailsViewModel
import kotlinx.coroutines.launch
import java.net.URLEncoder
import android.util.Log

class ProductDetailsFragment : Fragment() {

    private var _binding: FragmentProductDetailsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProductDetailsViewModel by viewModels()
    private var navigator: AppNavigator? = null
    private val shopId: String by lazy { arguments?.getString("shopId") ?: "" }
    private val productId: String by lazy { arguments?.getString("productId") ?: "" }
    private var quantity = 1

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
        _binding = FragmentProductDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        observeViewModel()
        setupListeners()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.product.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.productImageCard.visibility = View.GONE
                                binding.productNameTextView.visibility = View.GONE
                                binding.productPriceTextView.visibility = View.GONE
                                binding.productDescriptionTextView.visibility = View.GONE
                                binding.quantitySelectorLayout.visibility = View.GONE
                                binding.orderOnWhatsAppButton.visibility = View.GONE
                                binding.placeOrderButton.visibility = View.GONE
                                binding.addToCartButton.visibility = View.GONE
                                binding.editProductButton.visibility = View.GONE
                                binding.deleteProductButton.visibility = View.GONE
                                binding.emptyProductMessage.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.emptyProductMessage.visibility = View.GONE
                                binding.productImageCard.visibility = View.VISIBLE
                                binding.productNameTextView.visibility = View.VISIBLE
                                binding.productPriceTextView.visibility = View.VISIBLE
                                binding.productDescriptionTextView.visibility = View.VISIBLE
                                binding.quantitySelectorLayout.visibility = View.VISIBLE
                                
                                // Update UI based on ownership (will be called again when shop data loads)
                                updateUIBasedOnOwnership()

                                val product = resource.data
                                binding.productNameTextView.text = product.productName
                                binding.productPriceTextView.text = "₹ ${String.format("%.2f", product.price)}"
                                binding.productDescriptionTextView.text = product.description
                                Glide.with(requireContext()).load(product.productImage).into(binding.productImageView)
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.productImageCard.visibility = View.GONE
                                binding.productNameTextView.visibility = View.GONE
                                binding.productPriceTextView.visibility = View.GONE
                                binding.productDescriptionTextView.visibility = View.GONE
                                binding.quantitySelectorLayout.visibility = View.GONE
                                binding.orderOnWhatsAppButton.visibility = View.GONE
                                binding.placeOrderButton.visibility = View.GONE
                                binding.addToCartButton.visibility = View.GONE
                                binding.editProductButton.visibility = View.GONE
                                binding.deleteProductButton.visibility = View.GONE
                                binding.emptyProductMessage.visibility = View.VISIBLE
                                binding.emptyProductMessage.text = resource.message ?: "Product not found."
                                Toast.makeText(requireContext(), resource.message ?: "Error loading product", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    viewModel.shop.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                // Shop is loading
                            }
                            is Resource.Success -> {
                                // Shop data loaded, update UI based on ownership
                                updateUIBasedOnOwnership()
                            }
                            is Resource.Error -> {
                                // Shop loading failed
                            }
                        }
                    }
                }

                launch {
                    viewModel.orderStatus.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(requireContext(), "Order Placed!", Toast.LENGTH_SHORT).show()
                                navigator?.navigateTo(Destination.HomeFragment)
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                Toast.makeText(requireContext(), resource.message ?: "Error placing order", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    viewModel.cartStatus.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                // Show loading state if needed
                            }
                            is Resource.Success -> {
                                Toast.makeText(requireContext(), "Added to cart!", Toast.LENGTH_SHORT).show()
                            }
                            is Resource.Error -> {
                                Toast.makeText(requireContext(), resource.message ?: "Error adding to cart", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                launch {
                    viewModel.deleteStatus.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                // Show loading state if needed
                            }
                            is Resource.Success -> {
                                Toast.makeText(requireContext(), "Product deleted successfully", Toast.LENGTH_SHORT).show()
                                navigator?.navigateTo(Destination.HomeFragment)
                            }
                            is Resource.Error -> {
                                Toast.makeText(requireContext(), resource.message ?: "Error deleting product", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateUIBasedOnOwnership() {
        // Show different UI based on ownership
        Log.d("ProductDetailsFragment", "Updating UI based on ownership. isShopOwner: ${viewModel.isShopOwner}")
        if (viewModel.isShopOwner) {
            // Shop owner sees edit/delete options
            Log.d("ProductDetailsFragment", "Showing edit/delete buttons for shop owner")
            binding.orderOnWhatsAppButton.visibility = View.GONE
            binding.placeOrderButton.visibility = View.GONE
            binding.preOrderButton.visibility = View.GONE
            binding.addToCartButton.visibility = View.GONE
            binding.editProductButton.visibility = View.VISIBLE
            binding.deleteProductButton.visibility = View.VISIBLE
        } else {
            // Customer sees order/cart options
            Log.d("ProductDetailsFragment", "Showing order/cart buttons for customer")
            binding.orderOnWhatsAppButton.visibility = View.VISIBLE
            binding.placeOrderButton.visibility = View.VISIBLE
            binding.preOrderButton.visibility = View.VISIBLE
            binding.addToCartButton.visibility = View.VISIBLE
            binding.editProductButton.visibility = View.GONE
            binding.deleteProductButton.visibility = View.GONE
        }
    }

    private fun setupListeners() {
        binding.imgBack.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }

        binding.cartButton.setOnClickListener {
            navigator?.navigateTo(Destination.Cart)
        }

        // Quantity selector logic
        binding.decreaseQuantityButton.setOnClickListener {
            if (quantity > 1) {
                quantity--
                binding.quantityTextView.text = quantity.toString()
            }
        }

        binding.increaseQuantityButton.setOnClickListener {
            quantity++
            binding.quantityTextView.text = quantity.toString()
        }

        // Place Order Button Click
        binding.placeOrderButton.setOnClickListener {
            val productResource = viewModel.product.value
            val shopResource = viewModel.shop.value
            
            if (productResource is Resource.Success && shopResource is Resource.Success) {
                val product = productResource.data
                val shop = shopResource.data
                showPlaceOrderConfirmationDialog(product, shop, isPreOrder = false)
            } else {
                Toast.makeText(requireContext(), "Product or shop information not available", Toast.LENGTH_SHORT).show()
            }
        }

        // Pre-order Button Click
        binding.preOrderButton.setOnClickListener {
            val productResource = viewModel.product.value
            val shopResource = viewModel.shop.value
            
            if (productResource is Resource.Success && shopResource is Resource.Success) {
                val product = productResource.data
                val shop = shopResource.data
                showPreOrderDialog(product, shop)
            } else {
                Toast.makeText(requireContext(), "Product or shop information not available", Toast.LENGTH_SHORT).show()
            }
        }

        // Add to Cart Button Click
        binding.addToCartButton.setOnClickListener {
            val productResource = viewModel.product.value
            if (productResource is Resource.Success) {
                val product = productResource.data
                viewModel.addToCart(product, quantity)
            } else {
                Toast.makeText(requireContext(), "Product information not available", Toast.LENGTH_SHORT).show()
            }
        }

        // Edit Product Button Click (for shop owners)
        binding.editProductButton.setOnClickListener {
            val productResource = viewModel.product.value
            if (productResource is Resource.Success) {
                val product = productResource.data
                navigator?.navigateTo(Destination.AddEditProduct(product.shopId, product.productId))
            } else {
                Toast.makeText(requireContext(), "Product information not available", Toast.LENGTH_SHORT).show()
            }
        }

        // Delete Product Button Click (for shop owners)
        binding.deleteProductButton.setOnClickListener {
            val productResource = viewModel.product.value
            if (productResource is Resource.Success) {
                val product = productResource.data
                // Show confirmation dialog
                androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Delete Product")
                    .setMessage("Are you sure you want to delete '${product.productName}'? This action cannot be undone.")
                    .setPositiveButton("Delete") { _, _ ->
                        viewModel.deleteProduct(product)
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            } else {
                Toast.makeText(requireContext(), "Product information not available", Toast.LENGTH_SHORT).show()
            }
        }

        // Order on WhatsApp Button Click
        binding.orderOnWhatsAppButton.setOnClickListener {
            val productResource = viewModel.product.value
            val shopResource = viewModel.shop.value
            
            if (productResource is Resource.Success && shopResource is Resource.Success) {
                val product = productResource.data
                val shop = shopResource.data
                if (shop.phoneNumber.isBlank()) {
                    Toast.makeText(requireContext(), "This shop has not provided a WhatsApp number.", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val message = "Hi, I'd like to order: ${product.productName} (Quantity: $quantity)."
                val intent = Intent(Intent.ACTION_VIEW)
                intent.data = Uri.parse("https://api.whatsapp.com/send?phone=${shop.phoneNumber}&text=${URLEncoder.encode(message, "UTF-8")}")
                try {
                    startActivity(intent)
                } catch (e: android.content.ActivityNotFoundException) {
                    Toast.makeText(requireContext(), "WhatsApp not installed.", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(requireContext(), "Product or shop information not available", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showPlaceOrderConfirmationDialog(product: Product, shop: Shop, isPreOrder: Boolean = false) {
        val totalPrice = product.price * quantity
        
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle(if (isPreOrder) "Confirm Pre-order" else "Confirm Order")
            .setMessage(
                "You are about to place ${if (isPreOrder) "a pre-order" else "an order"}:\n\n" +
                "Product: ${product.productName}\n" +
                "Quantity: $quantity\n" +
                "Total Amount: ₹ ${String.format("%.2f", totalPrice)}\n\n" +
                "Do you want to proceed?"
            )
            .setPositiveButton(if (isPreOrder) "Yes, Place Pre-order" else "Yes, Place Order") { _, _ ->
                viewModel.placeOrderInDatabase(product, shop, quantity)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPreOrderDialog(product: Product, shop: Shop) {
        val dialogView = layoutInflater.inflate(com.livein.tenant.shops.R.layout.dialog_pre_order, null)
        val datePicker = dialogView.findViewById<android.widget.DatePicker>(com.livein.tenant.shops.R.id.datePicker)
        val timePicker = dialogView.findViewById<android.widget.TimePicker>(com.livein.tenant.shops.R.id.timePicker)
        val noteEditText = dialogView.findViewById<android.widget.EditText>(com.livein.tenant.shops.R.id.preOrderNoteEditText)
        
        // Set minimum date to today
        datePicker.minDate = System.currentTimeMillis()
        
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Schedule Pre-order")
            .setView(dialogView)
            .setPositiveButton("Confirm Pre-order") { _, _ ->
                val year = datePicker.year
                val month = datePicker.month
                val day = datePicker.dayOfMonth
                val hour = timePicker.hour
                val minute = timePicker.minute
                
                val calendar = java.util.Calendar.getInstance().apply {
                    set(year, month, day, hour, minute)
                }
                val preOrderDate = calendar.timeInMillis
                val preOrderTime = String.format("%02d:%02d", hour, minute)
                val preOrderNote = noteEditText.text.toString().trim()
                
                // Check if selected date/time is in the future
                if (preOrderDate <= System.currentTimeMillis()) {
                    Toast.makeText(requireContext(), "Please select a future date and time", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                
                viewModel.placeOrderInDatabase(
                    product, shop, quantity,
                    isPreOrder = true,
                    preOrderDate = preOrderDate,
                    preOrderTime = preOrderTime,
                    preOrderNote = preOrderNote
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
