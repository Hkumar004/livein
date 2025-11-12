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
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.databinding.FragmentCartBinding
import com.livein.tenant.shops.ui.adapters.CartAdapter
import com.livein.tenant.shops.ui.viewmodels.CartViewModel
import kotlinx.coroutines.launch

class CartFragment : Fragment() {

    private var _binding: FragmentCartBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CartViewModel by viewModels()
    private var navigator: AppNavigator? = null
    private lateinit var cartAdapter: CartAdapter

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
        _binding = FragmentCartBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeViewModel()
        setupListeners()
    }

    private fun setupRecyclerView() {
        cartAdapter = CartAdapter(
            onIncreaseQuantity = { item -> viewModel.increaseQuantity(item) },
            onDecreaseQuantity = { item -> viewModel.decreaseQuantity(item) },
            onRemoveItem = { item -> viewModel.removeItem(item) }
        )
        binding.cartRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = cartAdapter
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Observe cart items
                launch {
                    viewModel.cartItems.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.cartRecyclerView.visibility = View.GONE
                                binding.emptyCartMessage.visibility = View.GONE
                                binding.totalCardView.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                if (resource.data.isEmpty()) {
                                    binding.cartRecyclerView.visibility = View.GONE
                                    binding.totalCardView.visibility = View.GONE
                                    binding.emptyCartMessage.visibility = View.VISIBLE
                                } else {
                                    binding.cartRecyclerView.visibility = View.VISIBLE
                                    binding.totalCardView.visibility = View.VISIBLE
                                    binding.emptyCartMessage.visibility = View.GONE
                                    cartAdapter.submitList(resource.data)
                                    
                                    // Calculate and display total
                                    val totalPrice = resource.data.sumOf { it.price * it.quantity }
                                    binding.totalPriceTextView.text = "₹ ${String.format("%.2f", totalPrice)}"
                                }
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.cartRecyclerView.visibility = View.GONE
                                binding.totalCardView.visibility = View.GONE
                                binding.emptyCartMessage.visibility = View.VISIBLE
                                binding.emptyCartMessage.text = resource.message ?: "Error loading cart."
                                Toast.makeText(requireContext(), resource.message ?: "Error loading cart", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                // Observe place order status
                launch {
                    viewModel.placeOrderStatus.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.checkoutButton.isEnabled = false
                                binding.checkoutButton.text = "Placing Order..."
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.checkoutButton.isEnabled = true
                                binding.checkoutButton.text = "Proceed to Checkout"
                                
                                // Check if an order was actually placed using the flag
                                if (viewModel.hasOrderBeenPlaced()) {
                                    // Orders were placed successfully
                                    Toast.makeText(requireContext(), "Order(s) placed successfully!", Toast.LENGTH_SHORT).show()
                                    viewModel.resetPlaceOrderStatus()
                                    // Navigate to orders page after a short delay to allow cart to update
                                    binding.root.postDelayed({
                                        navigator?.navigateTo(Destination.CustomerOrders)
                                    }, 500)
                                } else {
                                    // This is initial state, don't show toast or navigate
                                    viewModel.resetPlaceOrderStatus()
                                }
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.checkoutButton.isEnabled = true
                                binding.checkoutButton.text = "Proceed to Checkout"
                                
                                // Show error message
                                val errorMessage = resource.message ?: "Error placing order"
                                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show()
                                
                                // If partial success (some orders placed), show a more informative message
                                if (errorMessage.contains("placed successfully")) {
                                    // Some orders succeeded - refresh cart to show remaining items
                                    // The cart will auto-refresh via the cartItems flow
                                }
                                
                                viewModel.resetPlaceOrderStatus()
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

        binding.checkoutButton.setOnClickListener {
            showCheckoutConfirmationDialog()
        }
    }

    private fun showCheckoutConfirmationDialog() {
        val cartResource = viewModel.cartItems.value
        if (cartResource is Resource.Success && cartResource.data.isNotEmpty()) {
            val cartItems = cartResource.data
            val totalPrice = cartItems.sumOf { it.price * it.quantity }
            val itemCount = cartItems.size
            val totalQuantity = cartItems.sumOf { it.quantity }
            
            // Group items by shop to show shop-wise breakdown
            val itemsByShop = cartItems.groupBy { it.shopId }
            val shopCount = itemsByShop.size
            
            val message = buildString {
                append("You are about to place order(s):\n\n")
                append("Total Items: $itemCount product(s)\n")
                append("Total Quantity: $totalQuantity\n")
                append("Total Amount: ₹ ${String.format("%.2f", totalPrice)}\n\n")
                
                if (shopCount > 1) {
                    append("Orders will be placed separately for $shopCount shops:\n")
                    itemsByShop.forEach { (shopId, items) ->
                        val shopTotal = items.sumOf { it.price * it.quantity }
                        append("• ${items.size} item(s) - ₹ ${String.format("%.2f", shopTotal)}\n")
                    }
                    append("\n")
                }
                
                append("Do you want to proceed with checkout?")
            }
            
            androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(if (shopCount > 1) "Confirm Orders" else "Confirm Order")
                .setMessage(message)
                .setPositiveButton("Yes, Place Order${if (shopCount > 1) "s" else ""}") { _, _ ->
                    // Disable button to prevent duplicate orders
                    binding.checkoutButton.isEnabled = false
                    viewModel.placeOrderFromCart()
                }
                .setNegativeButton("Cancel", null)
                .show()
        } else {
            Toast.makeText(requireContext(), "Your cart is empty", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

