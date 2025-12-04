package com.livein.tenant.chef

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.databinding.ItemChefNewOrderBinding
import com.livein.tenant.firebase.chef.ChefRequest

class NewOrdersAdapter(
    private val onAcceptClicked: (ChefRequest) -> Unit
) : ListAdapter<ChefRequest, NewOrdersAdapter.ViewHolder>(DiffCallback) {

    object DiffCallback : DiffUtil.ItemCallback<ChefRequest>() {
        override fun areItemsTheSame(oldItem: ChefRequest, newItem: ChefRequest): Boolean =
            oldItem.requestId == newItem.requestId

        override fun areContentsTheSame(oldItem: ChefRequest, newItem: ChefRequest): Boolean =
            oldItem == newItem
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChefNewOrderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(
        private val binding: ItemChefNewOrderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChefRequest) {
            binding.tvFoodDesc.text = item.foodDescription
            binding.tvQuantity.text = "Qty: ${item.quantity}"
            binding.btnAccept.setOnClickListener {
                onAcceptClicked(item)
            }
        }
    }
}


