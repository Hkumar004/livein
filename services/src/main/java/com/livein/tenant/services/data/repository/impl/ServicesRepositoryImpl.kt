package com.livein.tenant.services.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.domain.repository.ServicesRepository
import com.livein.tenant.services.data.model.ServiceRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ServicesRepositoryImpl : ServicesRepository {
    override fun getServiceRequests(societyId: String,flatDetails: String): Flow<Resource<List<ServiceRequest>>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("requests").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val requests = mutableListOf<ServiceRequest>()
                snapshot.children.forEach { data ->
                    val requestId = data.key ?: return@forEach
                    val request = data.getValue(ServiceRequest::class.java)
                    if (request != null && request.flatDetails == flatDetails) {
                        requests.add(request.copy(requestId = requestId))
                    }
                }
                trySend(Resource.Success(requests))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun saveServiceRequest(societyId: String, requestData: Map<String, Any>): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("requests").child(societyId)
            // Generate a unique request ID; here we use current time.
            val requestId = "REQ${System.currentTimeMillis()}"
            ref.child(requestId).setValue(requestData).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error saving request", e)
        }
    }
}
