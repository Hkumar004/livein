package com.livein.tenant.delivery_partner.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.delivery_partner.R
import com.livein.tenant.delivery_partner.databinding.ItemDeliveryAssignmentBinding
import com.livein.tenant.delivery_partner.model.DeliveryAssignment

class DeliveryAssignmentAdapter(private val onItemClick: (DeliveryAssignment) -> Unit) :
        ListAdapter<DeliveryAssignment, DeliveryAssignmentAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding =
                ItemDeliveryAssignmentBinding.inflate(
                        LayoutInflater.from(parent.context),
                        parent,
                        false
                )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemDeliveryAssignmentBinding) :
            RecyclerView.ViewHolder(binding.root) {

        init {
            binding.root.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onItemClick(getItem(position))
                }
            }
        }

        fun bind(assignment: DeliveryAssignment) {
            binding.tvChildName.text = assignment.childName
            binding.tvSocietyId.text = "Society: ${assignment.societyId}"

            binding.chipStatus.text = getStatusDisplayText(assignment.status)
            binding.chipStatus.chipBackgroundColor =
                    ColorStateList.valueOf(getStatusColor(assignment.status))
        }

        private fun getStatusDisplayText(status: String): String {
            return when (status) {
                "taken_from_homemaker" ->
                        binding.root.context.getString(R.string.status_taken_from_hm)
                "delivered_to_child", "delivered" ->
                        binding.root.context.getString(R.string.status_delivered)
                "cancelled" -> binding.root.context.getString(R.string.status_cancelled)
                else -> binding.root.context.getString(R.string.status_pending)
            }
        }

        private fun getStatusColor(status: String): Int {
            val context = binding.root.context
            return when (status) {
                "delivered_to_child", "delivered" ->
                        ContextCompat.getColor(context, R.color.status_delivered)
                "cancelled" -> ContextCompat.getColor(context, R.color.status_cancelled)
                else -> ContextCompat.getColor(context, R.color.status_pending)
            }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<DeliveryAssignment>() {
        override fun areItemsTheSame(
                oldItem: DeliveryAssignment,
                newItem: DeliveryAssignment
        ): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
                oldItem: DeliveryAssignment,
                newItem: DeliveryAssignment
        ): Boolean {
            return oldItem == newItem
        }
    }
}
