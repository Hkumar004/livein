package com.livein.tenant.home.data.repository.impl

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Bill
import com.livein.tenant.home.domain.repository.BillsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class BillRepositoryImpl : BillsRepository {
    override fun getUnpaidBills(userId: String): Flow<Resource<List<Bill>>> = callbackFlow {
        // Emit a loading state immediately.
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("bills").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val unpaidBills = mutableListOf<Bill>()
                snapshot.children.forEach { billType ->
                    val type = billType.key ?: return@forEach
                    billType.children.forEach { monthSnapshot ->
                        val month = monthSnapshot.key ?: return@forEach
                        val isPaid = monthSnapshot.child("is_paid").getValue(Boolean::class.java) ?: true
                        val bill = monthSnapshot.getValue(Bill::class.java)?.copy(type = type, month = month)
                        if (bill != null && !isPaid) {
                            unpaidBills.add(bill)
                        }
                    }
                }
                trySend(Resource.Success(unpaidBills))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}
