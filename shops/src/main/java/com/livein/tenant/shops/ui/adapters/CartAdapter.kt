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
import com.livein.tenant.shops.databinding.ItemCartBinding

class CartAdapter(
    private val onIncreaseQuantity: (CartItem) -> Unit,
    private val onDecreaseQuantity: (CartItem) -> Unit,
    private val onRemoveItem: (CartItem) -> Unit
) : ListAdapter<CartItem, CartAdapter.CartViewHolder>(CartDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CartViewHolder {
        val binding = ItemCartBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CartViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CartViewHolder, position: Int) {
        val cartItem = getItem(position)
        holder.bind(cartItem)
    }

    inner class CartViewHolder(private val binding: ItemCartBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(cartItem: CartItem) {
            binding.apply {
                productNameTextView.text = cartItem.productName
                
                // Category tag (optional)
                if (cartItem.category.isNotEmpty()) {
                    categoryTag.visibility = View.VISIBLE
                    categoryTag.text = cartItem.category
                } else {
                    categoryTag.visibility = View.GONE
                }
                
                productPriceTextView.text = "₹ ${String.format("%.2f", cartItem.price)} per unit"
                quantityTextView.text = cartItem.quantity.toString()
                
                val itemTotal = cartItem.price * cartItem.quantity
                itemTotalTextView.text = "₹ ${String.format("%.2f", itemTotal)}"

                // Load product image
                if (cartItem.productImage.isNotEmpty()) {
                    Glide.with(productImageView.context)
                        .load(cartItem.productImage)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .centerCrop()
                        .into(productImageView)
                } else {
                    Glide.with(productImageView.context)
                        .load(R.drawable.ic_add)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .centerCrop()
                        .into(productImageView)
                }

                // Click listeners
                increaseQuantityButton.setOnClickListener {
                    onIncreaseQuantity(cartItem)
                }

                decreaseQuantityButton.setOnClickListener {
                    onDecreaseQuantity(cartItem)
                }

                removeButton.setOnClickListener {
                    onRemoveItem(cartItem)
                }
            }
        }
    }

    private class CartDiffCallback : DiffUtil.ItemCallback<CartItem>() {
        override fun areItemsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem.productId == newItem.productId
        }

        override fun areContentsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem == newItem
        }
    }
}

