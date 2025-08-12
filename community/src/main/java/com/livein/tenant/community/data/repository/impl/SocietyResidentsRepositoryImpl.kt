package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.community.data.model.Resident
import com.livein.tenant.community.data.model.SocietyResidentsData
import com.livein.tenant.community.domain.repository.SocietyResidentsRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class SocietyResidentsRepositoryImpl : SocietyResidentsRepository {
    override fun getSocietyResidents(societyId: String): Flow<Resource<SocietyResidentsData>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("users")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val residents = mutableListOf<Resident>()
                val blocks = mutableSetOf<String>()
                snapshot.children.forEach { data ->
                    val resident = data.getValue(Resident::class.java)
                    if (resident != null && resident.societyId == societyId) {
                        residents.add(resident)
                        if (resident.block.isNotEmpty()) {
                            blocks.add(resident.block)
                        }
                    }
                }
                val result = SocietyResidentsData(residents = residents, blocks = blocks)
                trySend(Resource.Success(result))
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
