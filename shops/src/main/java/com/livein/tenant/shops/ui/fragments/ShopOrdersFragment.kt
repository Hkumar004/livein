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
import com.livein.tenant.shops.databinding.FragmentShopOrdersBinding
import com.livein.tenant.shops.ui.adapters.OrderListAdapter
import com.livein.tenant.shops.ui.viewmodels.ShopOrdersViewModel
import kotlinx.coroutines.launch

class ShopOrdersFragment : Fragment() {

    private var _binding: FragmentShopOrdersBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ShopOrdersViewModel by viewModels()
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
        _binding = FragmentShopOrdersBinding.inflate(inflater, container, false)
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
            onMarkCompleted = null, // Buttons removed from cards
            onCancelOrder = null, // Buttons removed from cards
            onOrderClick = { order -> 
                android.util.Log.d("ShopOrdersFragment", "Order clicked: shopId=${order.shopId}, orderId=${order.orderId}")
                // Navigate to order details screen
                try {
                    navigator?.navigateTo(Destination.ShopOrderDetails(order.shopId, order.orderId))
                    android.util.Log.d("ShopOrdersFragment", "Navigation called successfully")
                } catch (e: Exception) {
                    android.util.Log.e("ShopOrdersFragment", "Navigation error: ${e.message}", e)
                    Toast.makeText(requireContext(), "Error navigating to order details: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            },
            isShopOwner = true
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
        // Back button removed from layout - shop owners navigate only through bottom nav
        // No listeners needed as there's no back button
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
