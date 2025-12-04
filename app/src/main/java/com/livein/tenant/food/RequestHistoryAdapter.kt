package com.livein.tenant.food

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.R
import com.livein.tenant.firebase.chef.ChefRequest
import java.text.SimpleDateFormat
import java.util.*

class RequestHistoryAdapter(
    private var requests: List<ChefRequest> = emptyList()
) : RecyclerView.Adapter<RequestHistoryAdapter.ViewHolder>() {

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvFoodDescription: TextView = itemView.findViewById(R.id.tvFoodDescription)
        val tvQuantity: TextView = itemView.findViewById(R.id.tvQuantity)
        val tvStatus: TextView = itemView.findViewById(R.id.tvStatus)
        val layoutChefInfo: android.view.ViewGroup = itemView.findViewById(R.id.layoutChefInfo)
        val tvChefName: TextView = itemView.findViewById(R.id.tvChefName)
        val tvChefPhone: TextView = itemView.findViewById(R.id.tvChefPhone)
        val tvDate: TextView = itemView.findViewById(R.id.tvDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_request_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val request = requests[position]
        
        holder.tvFoodDescription.text = request.foodDescription
        holder.tvQuantity.text = "Qty: ${request.quantity}"
        
        // Set status with color
        holder.tvStatus.text = request.status
        when (request.status) {
            "PENDING" -> holder.tvStatus.setTextColor(
                holder.itemView.context.getColor(android.R.color.holo_orange_dark)
            )
            "ACCEPTED" -> holder.tvStatus.setTextColor(
                holder.itemView.context.getColor(android.R.color.holo_green_dark)
            )
            "COMPLETED" -> holder.tvStatus.setTextColor(
                holder.itemView.context.getColor(android.R.color.holo_blue_dark)
            )
        }
        
        // Show chef contact details if accepted or completed
        if (request.status == "ACCEPTED" || request.status == "COMPLETED") {
            if (request.acceptedByChefName != null) {
                holder.layoutChefInfo.visibility = View.VISIBLE
                holder.tvChefName.text = request.acceptedByChefName
                val chefPhone = request.acceptedByChefPhone ?: "N/A"
                holder.tvChefPhone.text = "Phone: $chefPhone"
            } else {
                holder.layoutChefInfo.visibility = View.GONE
            }
        } else {
            holder.layoutChefInfo.visibility = View.GONE
        }
        
        // Format date
        val dateFormat = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.getDefault())
        val date = Date(request.createdAt)
        holder.tvDate.text = "Date: ${dateFormat.format(date)}"
    }

    override fun getItemCount(): Int = requests.size

    fun updateRequests(newRequests: List<ChefRequest>) {
        requests = newRequests
        notifyDataSetChanged()
    }
}

