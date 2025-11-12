package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.shops.R
import com.livein.tenant.shops.databinding.ItemCategoryBinding

class ShopCategoryAdapter(
    private val onCategoryClick: (String) -> Unit
) : ListAdapter<String, ShopCategoryAdapter.CategoryViewHolder>(CategoryDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return CategoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = getItem(position)
        holder.bind(category)
    }

    inner class CategoryViewHolder(private val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(category: String) {
            binding.apply {
                textCategoryName.text = category
                
                // Try to get PNG image first, fallback to vector icon
                val context = root.context
                val resources = context.resources
                val packageName = context.packageName
                
                // Map categories to proper icon resource names
                // Supports both PNG and XML vector drawables
                val drawableName = when (category) {
                    "Restaurant" -> "ic_restaurant"
                    "Hotel" -> "ic_hotel"
                    "General Store" -> "ic_general_store"
                    "Grocery" -> "ic_grocery"
                    "Pharmacy" -> "ic_pharmacy"
                    "Clothing" -> "ic_clothing"
                    "Electronics" -> "ic_electronics"
                    "Beauty Salon" -> "ic_beauty_salon"
                    "Hardware" -> "ic_hardware"
                    "Stationery" -> "ic_stationery"
                    "Gift Shop" -> "ic_gift_shop"
                    "Book Store" -> "ic_book_store"
                    "Rentals" -> "ic_rentals"
                    "Iron Clothes" -> "ic_iron_clothes"
                    "Flowers" -> "ic_flowers"
                    "Bakery" -> "ic_bakery"
                    "Nuts" -> "ic_nuts"
                    "Ladies Fashion" -> "ic_ladies_fashion"
                    "Male Fashion" -> "ic_male_fashion" // Backward compatibility with old data
                    "Mens Fashion" -> "ic_male_fashion" // New name
                    "Kids Fashion" -> "ic_kids_fashion"
                    "Vegetables" -> "ic_vegetables"
                    "Pickles" -> "ic_pickles" // Backward compatibility with old data
                    "Pickles & Oils" -> "ic_pickles" // New name
                    "Stitching" -> "ic_stitching"
                    "Snacks & Sweets" -> "ic_snacks_sweets"
                    else -> "ic_other"
                }
                
                // Try to load drawable resource (supports both PNG and XML)
                val drawableResourceId = resources.getIdentifier(drawableName, "drawable", packageName)
                
                if (drawableResourceId != 0) {
                    // Use the drawable resource (can be PNG or XML vector)
                    imgCategoryIcon.setImageResource(drawableResourceId)
                } else {
                    // Fallback to a default if icon missing
                    val iconRes = R.drawable.ic_other
                    imgCategoryIcon.setImageResource(iconRes)
                }
                
                root.setOnClickListener { onCategoryClick(category) }
            }
        }
    }

    private class CategoryDiffCallback : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }

        override fun areContentsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }
    }
}

