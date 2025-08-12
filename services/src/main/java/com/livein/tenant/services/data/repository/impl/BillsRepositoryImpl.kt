package com.livein.tenant.services.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.Bill
import com.livein.tenant.services.domain.repository.BillsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BillsRepositoryImpl : BillsRepository {
    override fun getBills(userId: String): Flow<Resource<List<Bill>>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("bills").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val bills = mutableListOf<Bill>()
                snapshot.children.forEach { billTypeSnapshot ->
                    val type = billTypeSnapshot.key ?: return@forEach
                    billTypeSnapshot.children.forEach { monthSnapshot ->
                        val billId = monthSnapshot.key ?: return@forEach
                        val month = monthSnapshot.key ?: return@forEach
                        val isPaid = monthSnapshot.child("is_paid").getValue(Boolean::class.java) ?: false
                        val amount = monthSnapshot.child("amount").getValue(String::class.java) ?: "0"
                        val transactionId = monthSnapshot.child("transaction_id").getValue(String::class.java) ?: ""
                        val transactionDate = monthSnapshot.child("transaction_date").getValue(String::class.java) ?: ""
                        val transactionTime = monthSnapshot.child("transaction_time").getValue(String::class.java) ?: ""
                        val bill = Bill(
                            id = billId,
                            type = type,
                            month = month,
                            amount = amount,
                            is_paid = isPaid,
                            transaction_id = transactionId,
                            transaction_date = transactionDate,
                            transaction_time = transactionTime
                        )
                        bills.add(bill)
                    }
                }
                trySend(Resource.Success(bills))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun updateBillPayment(
        userId: String, type: String, month: String, updateMap: Map<String, Any>
    ): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("bills")
                .child(userId)
                .child(type)
                .child(month)
            ref.updateChildren(updateMap).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error updating payment", e)
        }
    }
}
