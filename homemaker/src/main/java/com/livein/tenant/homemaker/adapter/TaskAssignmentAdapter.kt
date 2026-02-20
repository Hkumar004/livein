package com.livein.tenant.homemaker.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.homemaker.databinding.ItemTaskAssignmentBinding
import com.livein.tenant.homemaker.model.HomemakerAssignment
import com.livein.tenant.homemaker.utils.DateHelper
import com.livein.tenant.homemaker.utils.HomemakerStatusHelper

/**
 * Adapter for displaying homemaker task assignments
 */
class TaskAssignmentAdapter(
    private val onItemClick: (HomemakerAssignment) -> Unit
) : ListAdapter<HomemakerAssignment, TaskAssignmentAdapter.TaskViewHolder>(TaskDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskAssignmentBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TaskViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class TaskViewHolder(
        private val binding: ItemTaskAssignmentBinding,
        private val onItemClick: (HomemakerAssignment) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(assignment: HomemakerAssignment) {
            binding.tvChildName.text = assignment.childName
            binding.tvDate.text = DateHelper.formatDateForDisplay(assignment.date)
            
            // Set status badge
            val statusBadge = HomemakerStatusHelper.getStatusBadge(assignment.status)
            binding.chipStatus.text = statusBadge.displayText
            binding.chipStatus.setChipBackgroundColorResource(android.R.color.transparent)
            binding.chipStatus.chipBackgroundColor = 
                android.content.res.ColorStateList.valueOf(statusBadge.color)
            
            // Set click listener
            binding.root.setOnClickListener {
                onItemClick(assignment)
            }
        }
    }

    class TaskDiffCallback : DiffUtil.ItemCallback<HomemakerAssignment>() {
        override fun areItemsTheSame(
            oldItem: HomemakerAssignment,
            newItem: HomemakerAssignment
        ): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(
            oldItem: HomemakerAssignment,
            newItem: HomemakerAssignment
        ): Boolean {
            return oldItem == newItem
        }
    }
}
