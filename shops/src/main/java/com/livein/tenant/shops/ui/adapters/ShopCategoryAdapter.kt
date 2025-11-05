package com.livein.tenant.shops.ui.adapters

import android.content.res.Resources
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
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
                
                // Map category names to their resource names (handle different naming conventions)
                val categoryResourceName = when (category) {
                    "Restaurant" -> "restaurant"
                    "Hotel" -> "hotel"
                    "General Store" -> "generalstore"
                    "Grocery" -> "glocery" // Note: typo in filename
                    "Pharmacy" -> "pharmacy"
                    "Clothing" -> "clothing"
                    "Electronics" -> "electronic" // Note: singular in filename
                    "Beauty Salon" -> "ic_beauty_salon"
                    "Hardware" -> "ic_hardware"
                    "Stationery" -> "ic_stationery"
                    "Gift Shop" -> "ic_gift_shop"
                    "Book Store" -> "ic_book_store"
                    "Fitness Center" -> "ic_fitness_center"
                    "Pet Shop" -> "ic_pet_shop"
                    "Other" -> "ic_other"
                    else -> "ic_other"
                }
                
                // Try to load PNG image first
                val pngResourceId = try {
                    resources.getIdentifier(categoryResourceName, "drawable", packageName)
                } catch (e: Exception) {
                    0
                }
                
                // If PNG exists and is not 0, use it; otherwise use vector icon
                if (pngResourceId != 0 && isPngResource(resources, pngResourceId)) {
                    // Use PNG image
                    Glide.with(context)
                        .load(pngResourceId)
                        .centerCrop()
                        .into(imgCategoryIcon)
                } else {
                    // Fallback to vector icon
                    val iconRes = when (category) {
                        "Restaurant" -> R.drawable.ic_restaurant
                        "Hotel" -> R.drawable.ic_hotel
                        "General Store" -> R.drawable.ic_general_store
                        "Grocery" -> R.drawable.ic_grocery
                        "Pharmacy" -> R.drawable.ic_pharmacy
                        "Clothing" -> R.drawable.ic_clothing
                        "Electronics" -> R.drawable.ic_electronics
                        "Beauty Salon" -> R.drawable.ic_beauty_salon
                        "Hardware" -> R.drawable.ic_hardware
                        "Stationery" -> R.drawable.ic_stationery
                        "Gift Shop" -> R.drawable.ic_gift_shop
                        "Book Store" -> R.drawable.ic_book_store
                        "Fitness Center" -> R.drawable.ic_fitness_center
                        "Pet Shop" -> R.drawable.ic_pet_shop
                        "Other" -> R.drawable.ic_other
                        else -> R.drawable.ic_other
                    }
                    imgCategoryIcon.setImageResource(iconRes)
                }
                
                root.setOnClickListener { onCategoryClick(category) }
            }
        }
        
        // Helper function to check if resource is a PNG (drawable)
        private fun isPngResource(resources: Resources, resourceId: Int): Boolean {
            return try {
                val resourceType = resources.getResourceTypeName(resourceId)
                resourceType == "drawable"
            } catch (e: Exception) {
                false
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

