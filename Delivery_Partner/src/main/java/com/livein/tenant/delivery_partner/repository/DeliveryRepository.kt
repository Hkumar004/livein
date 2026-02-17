package com.livein.tenant.delivery_partner.repository

import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.delivery_partner.model.DeliveryAssignment
import kotlinx.coroutines.tasks.await

class DeliveryRepository {

    private val db = FirebaseDatabase.getInstance().reference

    suspend fun fetchAssignments(userId: String, date: String): List<DeliveryAssignment> {
        return try {
            val snapshot = db.child("delivery_assignments")
                .child(userId)
                .child(date)
                .get()
                .await()
            
            val list = mutableListOf<DeliveryAssignment>()
            snapshot.children.forEach { child ->
                val assignment = child.getValue(DeliveryAssignment::class.java)
                if (assignment != null) {
                    list.add(assignment.copy(id = child.key ?: ""))
                }
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun updateStatus(
        userId: String,
        date: String,
        assignmentId: String,
        status: String,
        cancellationReason: String? = null
    ): Boolean {
        return try {
            val updates = mutableMapOf<String, Any>(
                "status" to status
            )
            if (cancellationReason != null) {
                updates["cancellationReason"] = cancellationReason
            }

            db.child("delivery_assignments")
                .child(userId)
                .child(date)
                .child(assignmentId)
                .updateChildren(updates)
                .await()
            true
        } catch (e: Exception) {
            false
        }
    }
}
