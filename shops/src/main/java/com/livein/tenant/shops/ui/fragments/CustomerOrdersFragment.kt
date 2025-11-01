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
        observeViewModel()
        setupListeners()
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
                        }
                        is Resource.Success -> {
                            binding.progressBar.visibility = View.GONE
                            if (resource.data.isEmpty()) {
                                binding.ordersRecyclerView.visibility = View.GONE
                                binding.emptyOrdersMessage.visibility = View.VISIBLE
                                binding.emptyOrdersMessage.text = "You haven't placed any orders."
                            } else {
                                binding.ordersRecyclerView.visibility = View.VISIBLE
                                binding.emptyOrdersMessage.visibility = View.GONE
                                orderListAdapter.submitList(resource.data)
                            }
                        }
                        is Resource.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.ordersRecyclerView.visibility = View.GONE
                            binding.emptyOrdersMessage.visibility = View.VISIBLE
                            binding.emptyOrdersMessage.text = resource.message ?: "Error loading orders."
                            Toast.makeText(requireContext(), resource.message ?: "Error loading orders", Toast.LENGTH_SHORT).show()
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
    }

    private fun showOrderDetailsDialog(order: com.livein.tenant.shops.data.model.Order) {
        val itemsText = order.items.joinToString("\n") { "• ${it.quantity} x ${it.productName} - ₹${String.format("%.2f", it.price * it.quantity)}" }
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


