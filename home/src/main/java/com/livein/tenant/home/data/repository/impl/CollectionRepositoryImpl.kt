package com.livein.tenant.home.data.repository.impl

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.CollectionItem
import com.livein.tenant.home.data.model.CollectionsData
import com.livein.tenant.home.domain.repository.CollectionsRepository
import com.livein.tenant.shared.components.PieSlice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class CollectionRepositoryImpl : CollectionsRepository {
    override fun getCollections(societyId: String): Flow<Resource<CollectionsData>> = callbackFlow {
        // Emit a loading state immediately.
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("collections").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val aggregatedData = mutableMapOf<String, Double>()
                val collectionItems = mutableListOf<CollectionItem>()
                // Clear any existing data (if needed)
                snapshot.children.forEach { child ->
                    val type = child.child("type").getValue(String::class.java)
                    val from = child.child("from").getValue(String::class.java)
                    val date = child.child("date").getValue(String::class.java)
                    val amountStr = child.child("amount").getValue(String::class.java)
                    val amount = amountStr?.toDoubleOrNull()

                    if (type != null && amount != null) {
                        aggregatedData[type] = (aggregatedData[type] ?: 0.0) + amount
                    }
                    if (type != null && from != null && date != null && amount != null) {
                        collectionItems.add(CollectionItem(type, from, date, "₹ $amount"))
                    }
                }

                val pieSlices = aggregatedData.map { (type, amount) ->
                    PieSlice(type, amount.toString())
                }

                val collectionsData = CollectionsData(
                    collectionItems = collectionItems,
                    pieSlices = pieSlices
                )
                trySend(Resource.Success(collectionsData))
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
