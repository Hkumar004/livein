package com.livein.tenant.shared.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView

class GenericAdapter<T>(
    private val context: Context,
    private val layoutResId: Int,
    private val onBind: (View, T, Int) -> Unit,
    private val onItemClick: ((T) -> Unit)? = null,
    // Optional custom diffing functions. Defaults to equality check.
    private val areItemsTheSame: ((oldItem: T, newItem: T) -> Boolean)? = null,
    private val areContentsTheSame: ((oldItem: T, newItem: T) -> Boolean)? = null
) : RecyclerView.Adapter<GenericAdapter<T>.ViewHolder>() {

    var data: List<T> = emptyList()
        set(newValue) {
            // Calculate the diff between the old and new list.
            val diffCallback = object : DiffUtil.Callback() {
                override fun getOldListSize(): Int = field.size
                override fun getNewListSize(): Int = newValue.size

                override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                    return areItemsTheSame?.invoke(field[oldItemPosition], newValue[newItemPosition])
                        ?: (field[oldItemPosition] == newValue[newItemPosition])
                }

                override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                    return areContentsTheSame?.invoke(field[oldItemPosition], newValue[newItemPosition])
                        ?: (field[oldItemPosition] == newValue[newItemPosition])
                }
            }
            val diffResult = DiffUtil.calculateDiff(diffCallback)
            field = newValue
            diffResult.dispatchUpdatesTo(this)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context).inflate(layoutResId, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = data[position]
        onBind(holder.itemView, item, position)
        holder.itemView.setOnClickListener {
            onItemClick?.invoke(item)
        }
    }

    override fun getItemCount(): Int = data.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView)
}

