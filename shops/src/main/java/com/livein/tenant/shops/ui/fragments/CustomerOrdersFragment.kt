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
import com.livein.tenant.shops.databinding.FragmentCustomerOrdersBinding
import com.livein.tenant.shops.ui.adapters.OrderListAdapter
import com.livein.tenant.shops.ui.viewmodels.CustomerOrdersViewModel
import kotlinx.coroutines.launch

class CustomerOrdersFragment : Fragment() {

    private var _binding: FragmentCustomerOrdersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: CustomerOrdersViewModel by viewModels()
    private var navigator: AppNavigator? = null
    private lateinit var orderListAdapter: OrderListAdapter
    private var selectedFilter: String? = "placed" // Default to "placed"
    private var allOrders: List<com.livein.tenant.shops.data.model.Order> = emptyList()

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
        _binding = FragmentCustomerOrdersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupListeners() // Setup listeners first so filter is ready when data loads
        observeViewModel()
    }

    private fun setupRecyclerView() {
        orderListAdapter = OrderListAdapter(
            onMarkCompleted = null,
            onCancelOrder = null,
            onOrderClick = { order -> showOrderDetailsDialog(order) },
            isShopOwner = false
        )
        binding.ordersRecyclerView.apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = orderListAdapter
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.orders.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.ordersRecyclerView.visibility = View.GONE
                            binding.emptyOrdersMessage.visibility = View.GONE
                            binding.filterChipGroup.visibility = View.GONE
                        }
                        is Resource.Success -> {
                            binding.progressBar.visibility = View.GONE
                            binding.filterChipGroup.visibility = View.VISIBLE
                            allOrders = resource.data
                            applyFilter()
                        }
                        is Resource.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.filterChipGroup.visibility = View.GONE
                            binding.ordersRecyclerView.visibility = View.GONE
                            binding.emptyOrdersMessage.visibility = View.VISIBLE
                            val errorMessage = resource.message ?: "Error loading orders."
                            binding.emptyOrdersMessage.text = errorMessage
                            Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }
    
    private fun applyFilter() {
        android.util.Log.d("CustomerOrdersFragment", "applyFilter: selectedFilter=$selectedFilter, allOrders.size=${allOrders.size}")
        
        // Log all order statuses for debugging
        allOrders.forEach { order ->
            android.util.Log.d("CustomerOrdersFragment", "Order ${order.orderId}: orderStatus='${order.orderStatus}'")
        }
        
        val filteredOrders = if (selectedFilter == null) {
            allOrders
        } else {
            allOrders.filter { order ->
                val orderStatusLower = order.orderStatus.trim().lowercase()
                val filterLower = selectedFilter?.trim()?.lowercase() ?: ""
                val matches = orderStatusLower == filterLower
                android.util.Log.d("CustomerOrdersFragment", "Filtering order ${order.orderId}: orderStatus='$orderStatusLower' vs filter='$filterLower' -> matches=$matches")
                matches
            }
        }
        
        android.util.Log.d("CustomerOrdersFragment", "Filtered orders count: ${filteredOrders.size}")
        
        if (filteredOrders.isEmpty()) {
            binding.ordersRecyclerView.visibility = View.GONE
            binding.emptyOrdersMessage.visibility = View.VISIBLE
            val filterText = when (selectedFilter?.lowercase()) {
                "placed" -> "placed"
                "completed" -> "completed"
                "cancelled" -> "cancelled"
                else -> ""
            }
            binding.emptyOrdersMessage.text = if (filterText.isNotEmpty()) {
                "You don't have any $filterText orders."
            } else {
                "You haven't placed any orders."
            }
        } else {
            binding.ordersRecyclerView.visibility = View.VISIBLE
            binding.emptyOrdersMessage.visibility = View.GONE
            orderListAdapter.submitList(filteredOrders)
        }
    }

    private fun setupListeners() {
        // Set default filter to "placed"
        selectedFilter = "placed"
        binding.filterPlaced.isChecked = true
        
        // Use ChipGroup's selection listener for better handling
        binding.filterChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (checkedIds.isEmpty()) {
                // No chip selected - shouldn't happen with selectionRequired=true, but handle it
                return@setOnCheckedStateChangeListener
            }
            
            val selectedChipId = checkedIds.first()
            when (selectedChipId) {
                binding.filterAll.id -> {
                    android.util.Log.d("CustomerOrdersFragment", "Filter All selected")
                    selectedFilter = null
                }
                binding.filterPlaced.id -> {
                    android.util.Log.d("CustomerOrdersFragment", "Filter Placed selected")
                    selectedFilter = "placed"
                }
                binding.filterCompleted.id -> {
                    android.util.Log.d("CustomerOrdersFragment", "Filter Completed selected")
                    selectedFilter = "completed"
                }
                binding.filterCancelled.id -> {
                    android.util.Log.d("CustomerOrdersFragment", "Filter Cancelled selected")
                    selectedFilter = "cancelled"
                }
            }
            applyFilter()
        }
    }

    private fun showOrderDetailsDialog(order: com.livein.tenant.shops.data.model.Order) {
        val itemsText = order.items.joinToString("\n") { item ->
            val categoryText = if (item.category.isNotEmpty()) " [${item.category}]" else ""
            "• ${item.quantity} x ${item.productName}$categoryText - ₹${String.format("%.2f", item.price * item.quantity)}"
        }
        val dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.getDefault())
        val orderDate = dateFormat.format(java.util.Date(order.timestamp))
        
        var detailsMessage = """
            Order ID: ${order.orderId}
            Shop: ${order.shopName}
            Status: ${order.orderStatus.replaceFirstChar { it.uppercaseChar() }}
            Order Date: $orderDate
            
            Order Items:
            $itemsText
            
            Total Amount: ₹ ${String.format("%.2f", order.totalPrice)}
        """.trimIndent()
        
        if (order.isPreOrder) {
            val scheduledDate = if (order.preOrderDate > 0L) {
                java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(java.util.Date(order.preOrderDate))
            } else ""
            detailsMessage += "\n\n📅 PRE-ORDER SCHEDULE:\n"
            detailsMessage += "• Scheduled Date: $scheduledDate\n"
            detailsMessage += "• Scheduled Time: ${order.preOrderTime}\n"
            if (order.preOrderNote.isNotEmpty()) {
                detailsMessage += "• Notes: ${order.preOrderNote}\n"
            }
        }
        
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Order Details")
            .setMessage(detailsMessage)
            .setPositiveButton("Close", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}


