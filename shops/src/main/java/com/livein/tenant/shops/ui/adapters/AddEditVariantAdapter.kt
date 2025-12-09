package com.livein.tenant.shops.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.ProductVariant

class AddEditVariantAdapter(
    private var items: List<ProductVariant>,
    private val onEdit: (index: Int, item: ProductVariant) -> Unit,
    private val onDelete: (index: Int, item: ProductVariant) -> Unit
) : RecyclerView.Adapter<AddEditVariantAdapter.VH>() {

    fun submitList(newItems: List<ProductVariant>) {
        this.items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_variant_draft, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.bind(item)
        holder.btnEdit.setOnClickListener { onEdit(position, item) }
        holder.btnDelete.setOnClickListener { onDelete(position, item) }
    }

    override fun getItemCount(): Int = items.size

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val name: TextView = itemView.findViewById(R.id.text_variant_name)
        private val price: TextView = itemView.findViewById(R.id.text_variant_price)
        private val availabilityIcon: android.widget.ImageView = itemView.findViewById(R.id.icon_availability_status)
        private val availabilityStatus: TextView = itemView.findViewById(R.id.text_availability_status)
        val btnEdit: MaterialButton = itemView.findViewById(R.id.btn_edit)
        val btnDelete: MaterialButton = itemView.findViewById(R.id.btn_delete)
        
        fun bind(item: ProductVariant) {
            name.text = item.name
            price.text = "₹${String.format("%.2f", item.price)}"
            
            // Update availability status
            if (item.isAvailable) {
                availabilityStatus.text = "Available"
                availabilityStatus.setTextColor(itemView.context.getColor(android.R.color.holo_green_dark))
                availabilityIcon.setImageResource(android.R.drawable.ic_menu_edit)
                availabilityIcon.setColorFilter(itemView.context.getColor(android.R.color.holo_green_dark))
            } else {
                availabilityStatus.text = "Not Available"
                availabilityStatus.setTextColor(itemView.context.getColor(android.R.color.holo_red_dark))
                availabilityIcon.setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
                availabilityIcon.setColorFilter(itemView.context.getColor(android.R.color.holo_red_dark))
            }
        }
    }
}


