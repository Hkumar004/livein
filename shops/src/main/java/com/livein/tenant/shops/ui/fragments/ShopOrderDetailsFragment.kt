package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.databinding.FragmentShopOrderDetailsBinding
import com.livein.tenant.shops.ui.adapters.OrderProductAdapter
import com.livein.tenant.shops.ui.viewmodels.ShopOrderDetailsViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class ShopOrderDetailsFragment : Fragment() {

    private var _binding: FragmentShopOrderDetailsBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    
    private val shopId: String by lazy { arguments?.getString("shopId") ?: "" }
    private val orderId: String by lazy { arguments?.getString("orderId") ?: "" }
    
    private val viewModel: ShopOrderDetailsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ShopOrderDetailsViewModel(shopId, orderId) as T
            }
        }
    }
    
    private lateinit var productAdapter: OrderProductAdapter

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
        _binding = FragmentShopOrderDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        productAdapter = OrderProductAdapter()
        binding.productsRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = productAdapter
        }
    }

    private fun setupListeners() {
        // No back button - shop owners navigate only through bottom nav
        binding.imgBack.visibility = View.GONE
        
        binding.btnMarkCompleted.setOnClickListener {
            val order = viewModel.order.value
            if (order is Resource.Success) {
                viewModel.updateOrderStatus(order.data, "completed")
            }
        }
        
        binding.btnCancelOrder.setOnClickListener {
            val order = viewModel.order.value
            if (order is Resource.Success) {
                // Show confirmation dialog
                androidx.appcompat.app.AlertDialog.Builder(requireContext())
                    .setTitle("Cancel Order")
                    .setMessage("Are you sure you want to cancel this order?")
                    .setPositiveButton("Yes, Cancel") { _, _ ->
                        viewModel.updateOrderStatus(order.data, "cancelled")
                    }
                    .setNegativeButton("No", null)
                    .show()
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                launch {
                    viewModel.order.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                binding.progressBar.visibility = View.VISIBLE
                                binding.scrollContent.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                binding.progressBar.visibility = View.GONE
                                binding.scrollContent.visibility = View.VISIBLE
                                displayOrderDetails(resource.data)
                            }
                            is Resource.Error -> {
                                binding.progressBar.visibility = View.GONE
                                binding.scrollContent.visibility = View.GONE
                                Toast.makeText(requireContext(), resource.message ?: "Error loading order", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                
                launch {
                    viewModel.updateStatus.collect { resource ->
                        when (resource) {
                            is Resource.Loading -> {
                                // Only disable buttons if an update was actually initiated
                                // (not on initial Loading state)
                                if (viewModel.hasInitiatedUpdate) {
                                    binding.btnMarkCompleted.isEnabled = false
                                    binding.btnCancelOrder.isEnabled = false
                                }
                            }
                            is Resource.Success -> {
                                // Only show toast and navigate if an update was actually initiated
                                // (not on initial Success state)
                                if (viewModel.hasInitiatedUpdate) {
                                    Toast.makeText(requireContext(), "Order status updated successfully", Toast.LENGTH_SHORT).show()
                                    // Navigate back to orders list
                                    navigator?.navigateTo(Destination.ShopOrders(shopId))
                                }
                            }
                            is Resource.Error -> {
                                binding.btnMarkCompleted.isEnabled = true
                                binding.btnCancelOrder.isEnabled = true
                                // Only show error if an update was actually initiated
                                if (viewModel.hasInitiatedUpdate) {
                                    Toast.makeText(requireContext(), resource.message ?: "Error updating order status", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun displayOrderDetails(order: Order) {
        binding.apply {
            // Order ID
            textOrderId.text = "Order #${order.orderId.takeLast(8)}"
            
            // Order Status Badge
            val statusColor = when (order.orderStatus.lowercase()) {
                "completed" -> com.livein.tenant.shops.R.drawable.status_completed_bg
                "cancelled" -> com.livein.tenant.shops.R.drawable.status_cancelled_bg
                "placed" -> com.livein.tenant.shops.R.drawable.status_placed_bg
                else -> com.livein.tenant.shops.R.drawable.status_placed_bg
            }
            textOrderStatus.setBackgroundResource(statusColor)
            textOrderStatus.text = order.orderStatus.replaceFirstChar { it.uppercaseChar() }
            
            // Pre-order tag
            if (order.isPreOrder) {
                cardPreOrder.visibility = View.VISIBLE
                val dateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                val scheduledDate = if (order.preOrderDate > 0L) {
                    dateFormat.format(Date(order.preOrderDate))
                } else ""
                textScheduledDate.text = scheduledDate
                textScheduledTime.text = order.preOrderTime
                if (order.preOrderNote.isNotEmpty()) {
                    textPreOrderNote.visibility = View.VISIBLE
                    textPreOrderNote.text = order.preOrderNote
                } else {
                    textPreOrderNote.visibility = View.GONE
                }
            } else {
                cardPreOrder.visibility = View.GONE
            }
            
            // Order Date
            val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
            textOrderDate.text = dateFormat.format(Date(order.timestamp))
            
            // Customer Information
            textCustomerName.text = order.customerName
            textCustomerContact.text = order.customerContact
            textCustomerEmail.text = order.customerEmail
            textCustomerSociety.text = order.customerSocietyName
            textCustomerFlat.text = order.customerFlatDetails
            
            // Products
            if (order.items.isNotEmpty()) {
                productAdapter.submitList(order.items)
                productsRecyclerView.visibility = View.VISIBLE
            } else {
                productsRecyclerView.visibility = View.GONE
            }
            
            // Total Price
            textTotalPrice.text = "₹ ${String.format("%.2f", order.totalPrice)}"
            
            // Action Buttons - Only show for "placed" orders
            if (order.orderStatus.lowercase() == "placed") {
                buttonsContainer.visibility = View.VISIBLE
                btnMarkCompleted.isEnabled = true
                btnCancelOrder.isEnabled = true
            } else {
                buttonsContainer.visibility = View.GONE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

