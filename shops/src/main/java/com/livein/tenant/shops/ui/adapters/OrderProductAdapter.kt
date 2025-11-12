package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.databinding.ItemOrderProductBinding

class OrderProductAdapter : ListAdapter<CartItem, OrderProductAdapter.ProductViewHolder>(ProductDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemOrderProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    inner class ProductViewHolder(private val binding: ItemOrderProductBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: CartItem) {
            binding.apply {
                // Product name
                productNameTextView.text = item.productName
                
                // Category tag (optional)
                if (item.category.isNotEmpty()) {
                    categoryTag.visibility = View.VISIBLE
                    categoryTag.text = item.category
                } else {
                    categoryTag.visibility = View.GONE
                }
                
                // Quantity
                quantityTextView.text = "Qty: ${item.quantity}"
                
                // Price (per unit * quantity)
                val totalPrice = item.price * item.quantity
                val priceText = if (totalPrice == totalPrice.toInt().toDouble()) {
                    "₹${totalPrice.toInt()}"
                } else {
                    "₹${String.format("%.2f", totalPrice)}"
                }
                priceTextView.text = priceText
                
                // Load product image
                if (item.productImage.isNotEmpty()) {
                    Glide.with(productImage.context)
                        .load(item.productImage)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .centerCrop()
                        .into(productImage)
                } else {
                    Glide.with(productImage.context)
                        .load(R.drawable.ic_add)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .centerCrop()
                        .into(productImage)
                }
            }
        }
    }

    private class ProductDiffCallback : DiffUtil.ItemCallback<CartItem>() {
        override fun areItemsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem.productId == newItem.productId
        }

        override fun areContentsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem == newItem
        }
    }
}

