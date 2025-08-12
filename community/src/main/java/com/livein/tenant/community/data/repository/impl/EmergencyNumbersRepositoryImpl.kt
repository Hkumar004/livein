package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.domain.repository.EmergencyNumbersRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class EmergencyNumbersRepositoryImpl : EmergencyNumbersRepository {
    override fun getEmergencyContacts(societyId: String): Flow<Resource<List<Contact>>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance()
            .getReference("emergency_numbers")
            .child(societyId)
            .child("contacts")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val contacts = mutableListOf<Contact>()
                snapshot.children.forEach { data ->
                    data.getValue(Contact::class.java)?.let { contact ->
                        contacts.add(contact)
                    }
                }
                trySend(Resource.Success(contacts))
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
