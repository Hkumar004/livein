package com.livein.tenant.chef

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.databinding.ItemChefActiveOrderBinding
import com.livein.tenant.firebase.chef.ChefRequest

class ActiveOrdersAdapter(
    private val onCompletedClicked: (ChefRequest) -> Unit
) : ListAdapter<ChefRequest, ActiveOrdersAdapter.ViewHolder>(DiffCallback) {

    object DiffCallback : DiffUtil.ItemCallback<ChefRequest>() {
        override fun areItemsTheSame(oldItem: ChefRequest, newItem: ChefRequest): Boolean =
            oldItem.requestId == newItem.requestId

        override fun areContentsTheSame(oldItem: ChefRequest, newItem: ChefRequest): Boolean =
            oldItem == newItem
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChefActiveOrderBinding.inflate(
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
        private val binding: ItemChefActiveOrderBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: ChefRequest) {
            binding.tvTenantName.text = item.tenantName
            binding.tvTenantPhone.text = item.tenantPhone
            binding.tvFoodDesc.text = item.foodDescription
            binding.btnCompleted.setOnClickListener {
                onCompletedClicked(item)
            }
        }
    }
}


