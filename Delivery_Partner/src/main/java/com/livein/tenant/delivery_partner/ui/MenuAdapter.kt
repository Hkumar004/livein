package com.livein.tenant.delivery_partner.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.delivery_partner.databinding.ItemMenuBinding
import com.livein.tenant.delivery_partner.model.MenuUiItem

class MenuAdapter(private var items: List<MenuUiItem>) :
        RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val binding = ItemMenuBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MenuViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    fun updateItems(newItems: List<MenuUiItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    class MenuViewHolder(private val binding: ItemMenuBinding) :
            RecyclerView.ViewHolder(binding.root) {

        fun bind(uiItem: MenuUiItem) {
            binding.tvItemName.text = uiItem.foodItem.name
            binding.tvItemDescription.text = uiItem.foodItem.description
            binding.tvItemType.text = uiItem.foodItem.type
            binding.tvMealTypeTag.text = uiItem.mealType

            binding.tvItemDescription.visibility =
                    if (uiItem.foodItem.description.isEmpty()) View.GONE else View.VISIBLE
        }
    }
}
