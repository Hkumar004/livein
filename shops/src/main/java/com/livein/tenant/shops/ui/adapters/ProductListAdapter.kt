package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.databinding.ItemProductBinding

class ProductListAdapter(
    private val onProductClick: (Product) -> Unit,
    private val onAddClick: (Product) -> Unit,
    private var isShopOwner: Boolean = false
) : ListAdapter<Product, ProductListAdapter.ProductViewHolder>(ProductDiffCallback()) {
    
    fun updateShopOwnerStatus(isShopOwner: Boolean) {
        this.isShopOwner = isShopOwner
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val binding = ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = getItem(position)
        holder.bind(product)
    }

    inner class ProductViewHolder(private val binding: ItemProductBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(product: Product) {
            binding.apply {
                // Product name
                productName.text = product.productName
                
                // Product image
                Glide.with(root.context)
                    .load(product.productImage)
                    .centerCrop()
                    .into(productImage)
                
                // Price - format as integer if no decimals
                val priceInt = product.price.toInt()
                val priceText = if (product.price == priceInt.toDouble()) {
                    "₹$priceInt"
                } else {
                    "₹${String.format("%.2f", product.price)}"
                }
                productPrice.text = priceText
                
                // Hide original price (not in current data model)
                originalPrice.visibility = View.GONE
                
                // Hide rating (not in current data model)
                productRating.visibility = View.GONE
                
                // Hide vegetarian indicator (not in current data model)
                vegetarianIndicator.visibility = View.GONE
                
                // Hide ADD button for shop owners (they manage products, not order)
                btnAdd.visibility = if (isShopOwner) View.GONE else View.VISIBLE
                
                // Product card click - navigate to details
                root.setOnClickListener { onProductClick(product) }
                
                // ADD button click - add to cart (only for non-shop owners)
                btnAdd.setOnClickListener {
                    onAddClick(product)
                }
            }
        }
    }

    private class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem.productId == newItem.productId
        }

        override fun areContentsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem == newItem
        }
    }
}
