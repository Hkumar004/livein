package com.livein.tenant.home.ui.adapters

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.home.databinding.ItemMenuBinding
import com.livein.tenant.home.data.model.MenuUiItem

class MenuAdapter : RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    private val items = mutableListOf<MenuUiItem>()

    @SuppressLint("NotifyDataSetChanged")
    fun submitList(newItems: List<MenuUiItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val binding = ItemMenuBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MenuViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class MenuViewHolder(private val binding: ItemMenuBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(uiItem: MenuUiItem) {
            val item = uiItem.foodItem
            binding.tvItemName.text = item.name
            binding.tvItemDescription.text = item.description
            binding.tvItemType.text = item.type.replaceFirstChar { it.uppercase() }
            binding.tvMealTypeTag.text = uiItem.mealType.replaceFirstChar { it.uppercase() }
            
            when (uiItem.mealType.lowercase()) {
                "breakfast" -> binding.tvMealTypeTag.setBackgroundColor(Color.parseColor("#E3F2FD"))
                "lunch" -> binding.tvMealTypeTag.setBackgroundColor(Color.parseColor("#FFF3E0"))
                "dinner" -> binding.tvMealTypeTag.setBackgroundColor(Color.parseColor("#F3E5F5"))
            }
        }
    }
}
