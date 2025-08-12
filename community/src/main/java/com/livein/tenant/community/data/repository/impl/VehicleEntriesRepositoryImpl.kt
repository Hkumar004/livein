package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.community.data.model.VehicleEntry
import com.livein.tenant.community.data.model.VehicleEntriesData
import com.livein.tenant.community.domain.repository.VehicleEntriesRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class VehicleEntriesRepositoryImpl : VehicleEntriesRepository {
    override fun getVehicleEntries(societyId: String): Flow<Resource<VehicleEntriesData>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("vehicle_entries").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val entries = mutableListOf<VehicleEntry>()
                var totalEntries = 0
                var parkedCount = 0
                var exitedCount = 0
                snapshot.children.forEach { data ->
                    val entry = data.getValue(VehicleEntry::class.java)
                    entry?.let {
                        totalEntries++
                        when (it.status) {
                            "Parked" -> parkedCount++
                            "Exited" -> exitedCount++
                        }
                        entries.add(it.copy(id = data.key ?: ""))
                    }
                }
                val aggregatedData = VehicleEntriesData(
                    entries = entries,
                    totalEntries = totalEntries,
                    parkedCount = parkedCount,
                    exitedCount = exitedCount
                )
                trySend(Resource.Success(aggregatedData))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun updateVehicleStatus(societyId: String, vehicleId: String, newStatus: String): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("vehicle_entries")
                .child(societyId).child(vehicleId).child("status")
            ref.setValue(newStatus).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error updating status", e)
        }
    }
}
