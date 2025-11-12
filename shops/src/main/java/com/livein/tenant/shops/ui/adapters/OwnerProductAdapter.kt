package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.databinding.ItemOwnerProductBinding

class OwnerProductAdapter(
    private val onEditClick: (Product) -> Unit,
    private val onDeleteClick: (Product) -> Unit
) : ListAdapter<Product, OwnerProductAdapter.OwnerProductViewHolder>(ProductDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OwnerProductViewHolder {
        val binding = ItemOwnerProductBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return OwnerProductViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OwnerProductViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class OwnerProductViewHolder(
        private val binding: ItemOwnerProductBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(product: Product) {
            binding.apply {
                textProductName.text = product.productName
                
                // Category tag (optional)
                if (product.category.isNotEmpty()) {
                    categoryTag.visibility = android.view.View.VISIBLE
                    categoryTag.text = product.category
                } else {
                    categoryTag.visibility = android.view.View.GONE
                }
                
                // Price is no longer on Product - it's on variants/services
                when (product.productModel) {
                    "E_COMMERCE" -> textProductPrice.text = "View Variants"
                    "CLASSIFIED" -> textProductPrice.text = "View Listing"
                    "SERVICE" -> textProductPrice.text = "View Menu"
                    else -> textProductPrice.text = "N/A"
                }

                // Load product image using Glide
                if (product.productImage.isNotEmpty()) {
                    Glide.with(imgProductImage.context)
                        .load(product.productImage)
                        .placeholder(R.drawable.ic_add)
                        .error(R.drawable.ic_add)
                        .into(imgProductImage)
                } else {
                    imgProductImage.setImageResource(R.drawable.ic_add)
                }

                // Set click listeners
                btnEdit.setOnClickListener {
                    onEditClick(product)
                }

                btnDelete.setOnClickListener {
                    onDeleteClick(product)
                }
            }
        }
    }

    class ProductDiffCallback : DiffUtil.ItemCallback<Product>() {
        override fun areItemsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem.productId == newItem.productId
        }

        override fun areContentsTheSame(oldItem: Product, newItem: Product): Boolean {
            return oldItem == newItem
        }
    }
}
