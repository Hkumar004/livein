package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.databinding.ItemOrderProductImageBinding

class OrderProductImageAdapter : ListAdapter<CartItem, OrderProductImageAdapter.ProductImageViewHolder>(ProductImageDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductImageViewHolder {
        val binding = ItemOrderProductImageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductImageViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductImageViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    inner class ProductImageViewHolder(private val binding: ItemOrderProductImageBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: CartItem) {
            binding.apply {
                // Set quantity badge
                quantityBadge.text = item.quantity.toString()
                quantityBadge.visibility = if (item.quantity > 1) android.view.View.VISIBLE else android.view.View.GONE
                
                // Load product image - if empty, try to fetch from productId
                if (item.productImage.isNotEmpty()) {
                    Glide.with(productImage.context)
                        .load(item.productImage)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .centerCrop()
                        .into(productImage)
                } else {
                    // Show placeholder if product image is not available
                    // Note: In a production app, you might want to fetch the product image here
                    // For now, we'll show placeholder - the image will be fetched when placing order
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

    private class ProductImageDiffCallback : DiffUtil.ItemCallback<CartItem>() {
        override fun areItemsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem.productId == newItem.productId
        }

        override fun areContentsTheSame(oldItem: CartItem, newItem: CartItem): Boolean {
            return oldItem == newItem
        }
    }
}

