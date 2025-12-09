package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.databinding.ItemShopBinding

class ShopListAdapter(
    private val onShopClick: (Shop) -> Unit
) : ListAdapter<Shop, ShopListAdapter.ShopViewHolder>(ShopDiffCallback()) {

    private val currentUserId = FirebaseAuth.getInstance().currentUser?.uid

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ShopViewHolder {
        val binding = ItemShopBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ShopViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ShopViewHolder, position: Int) {
        val shop = getItem(position)
        holder.bind(shop)
    }

    inner class ShopViewHolder(private val binding: ItemShopBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(shop: Shop) {
            binding.apply {
                shopName.text = shop.shopName
                shopLocation.text = shop.location
                
                // Load shop image with Glide - rounded corners for modern look
                Glide.with(root.context)
                    .load(shop.shopImage)
                    .centerCrop()
                    .placeholder(com.livein.tenant.shops.R.drawable.ic_add)
                    .error(com.livein.tenant.shops.R.drawable.ic_add)
                    .into(shopImage)
                
                // Apply rounded corners to image
                shopImage.clipToOutline = true

                // Show "Your Shop" badge if this shop belongs to the current user
                if (currentUserId != null && shop.ownerUserId == currentUserId) {
                    yourShopBadge.visibility = View.VISIBLE
                } else {
                    yourShopBadge.visibility = View.GONE
                }
                
                // Show catalog type badge if catalogType is available
                if (!shop.catalogType.isNullOrEmpty()) {
                    shopCategoryBadge.text = shop.catalogType
                    shopCategoryBadge.visibility = View.VISIBLE
                } else {
                    shopCategoryBadge.visibility = View.GONE
                }

                root.setOnClickListener { onShopClick(shop) }
            }
        }
    }

    private class ShopDiffCallback : DiffUtil.ItemCallback<Shop>() {
        override fun areItemsTheSame(oldItem: Shop, newItem: Shop): Boolean {
            return oldItem.shopId == newItem.shopId
        }

        override fun areContentsTheSame(oldItem: Shop, newItem: Shop): Boolean {
            return oldItem == newItem
        }
    }
}
