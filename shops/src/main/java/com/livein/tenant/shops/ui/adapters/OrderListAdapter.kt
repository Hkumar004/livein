package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.databinding.ItemOrderBinding
import com.livein.tenant.shops.ui.adapters.OrderProductAdapter
import java.text.SimpleDateFormat
import java.util.*

class OrderListAdapter(
    private val onMarkCompleted: ((Order) -> Unit)? = null,
    private val onCancelOrder: ((Order) -> Unit)? = null,
    private val onOrderClick: ((Order) -> Unit)? = null,
    private val isShopOwner: Boolean = false
) : ListAdapter<Order, OrderListAdapter.OrderViewHolder>(OrderDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val binding = ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return OrderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        val order = getItem(position)
        holder.bind(order)
    }

    inner class OrderViewHolder(private val binding: ItemOrderBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(order: Order) {
            binding.apply {
                orderIdTextView.text = "Order #${order.orderId.takeLast(6)}"
                orderTotalTextView.text = "₹ ${String.format("%.2f", order.totalPrice)}"
                
                // Setup product list recycler view - Vertical list of product cards
                if (order.items.isNotEmpty()) {
                    productsRecyclerView.visibility = View.VISIBLE
                    
                    // Create or reuse adapter for vertical product list
                    val productAdapter = if (productsRecyclerView.adapter == null) {
                        OrderProductAdapter().also {
                            val layoutManager = LinearLayoutManager(
                                root.context,
                                LinearLayoutManager.VERTICAL,
                                false
                            )
                            productsRecyclerView.layoutManager = layoutManager
                            productsRecyclerView.adapter = it
                        }
                    } else {
                        productsRecyclerView.adapter as OrderProductAdapter
                    }
                    productAdapter.submitList(order.items)
                } else {
                    productsRecyclerView.visibility = View.GONE
                }
                
                // Show pre-order tag if applicable
                if (order.isPreOrder) {
                    preOrderTag.visibility = View.VISIBLE
                    android.util.Log.d("OrderListAdapter", "Showing pre-order tag for order: ${order.orderId}, shopOwner=$isShopOwner")
                    // Show both order date and scheduled date/time for pre-orders
                    val orderDate = formatTimestamp(order.timestamp)
                    if (order.preOrderDate > 0L) {
                        val dateFormat = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault())
                        val scheduledDate = dateFormat.format(java.util.Date(order.preOrderDate))
                        orderTimestampTextView.text = "Ordered: $orderDate\nScheduled: $scheduledDate ${order.preOrderTime}"
                    } else {
                        orderTimestampTextView.text = "Ordered: $orderDate"
                    }
                } else {
                    preOrderTag.visibility = View.GONE
                    orderTimestampTextView.text = formatTimestamp(order.timestamp)
                }
                
                // Show shop name for customers (non-shop owners)
                if (!isShopOwner) {
                    if (order.shopName.isNotEmpty()) {
                        shopNameTextView.text = "🏪 ${order.shopName}"
                        shopNameTextView.visibility = View.VISIBLE
                    } else {
                        shopNameTextView.visibility = View.GONE
                    }
                } else {
                    shopNameTextView.visibility = View.GONE
                }
                
                // Set status badge color based on status - make it clearly visible
                val statusColor = when (order.orderStatus.lowercase()) {
                    "completed" -> R.drawable.status_completed_bg
                    "cancelled" -> R.drawable.status_cancelled_bg
                    "placed" -> R.drawable.status_placed_bg
                    else -> R.drawable.status_placed_bg // Default to placed/pending for unknown statuses
                }
                orderStatusTextView.setBackgroundResource(statusColor)
                
                // Make status text bold and more prominent
                orderStatusTextView.text = order.orderStatus.replaceFirstChar { it.uppercaseChar() }
                orderStatusTextView.textSize = 13f // Slightly larger for better visibility
                
                // Set click listener for order card (both shop owners and customers can see details)
                if (onOrderClick != null) {
                    root.setOnClickListener {
                        onOrderClick.invoke(order)
                    }
                } else {
                    root.setOnClickListener(null)
                }
                
                // Show/hide status update buttons for shop owner only
                // Note: actionButtonsLayout is a LinearLayout, not directly in binding
                // We'll control button visibility directly
                if (isShopOwner) {
                    when (order.orderStatus.lowercase()) {
                        "placed" -> {
                            markCompletedButton.visibility = View.VISIBLE
                            cancelOrderButton.visibility = View.VISIBLE
                            // Find parent LinearLayout and show it
                            val parent = markCompletedButton.parent as? ViewGroup
                            parent?.visibility = View.VISIBLE
                        }
                        else -> {
                            markCompletedButton.visibility = View.GONE
                            cancelOrderButton.visibility = View.GONE
                            val parent = markCompletedButton.parent as? ViewGroup
                            parent?.visibility = View.GONE
                        }
                    }
                    
                    // Set click listeners
                    markCompletedButton.setOnClickListener {
                        onMarkCompleted?.invoke(order)
                    }
                    cancelOrderButton.setOnClickListener {
                        onCancelOrder?.invoke(order)
                    }
                } else {
                    markCompletedButton.visibility = View.GONE
                    cancelOrderButton.visibility = View.GONE
                    val parent = markCompletedButton.parent as? ViewGroup
                    parent?.visibility = View.GONE
                }
            }
        }

        private fun formatOrderItems(items: List<com.livein.tenant.shops.data.model.CartItem>): String {
            if (items.isEmpty()) return "No items"
            return items.joinToString("\n") { "• ${it.quantity} x ${it.productName}" }
        }

        private fun formatTimestamp(timestamp: Long): String {
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            return dateFormat.format(Date(timestamp))
        }
    }

    private class OrderDiffCallback : DiffUtil.ItemCallback<Order>() {
        override fun areItemsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem.orderId == newItem.orderId
        }

        override fun areContentsTheSame(oldItem: Order, newItem: Order): Boolean {
            return oldItem == newItem
        }
    }
}
