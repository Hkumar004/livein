package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.community.data.model.ContactCategory
import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.domain.repository.LocalDirectoryRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class LocalDirectoryRepositoryImpl : LocalDirectoryRepository {
    override fun getLocalDirectoryData(societyId: String): Flow<Resource<ContactData>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("local_directory").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val categories = mutableMapOf<String, ContactCategory>()
                val keys = mutableListOf<String>()
                snapshot.children.forEach { data ->
                    val key = data.key
                    if (key != null) {
                        data.getValue(ContactCategory::class.java)?.let { category ->
                            categories[key] = category
                            keys.add(key)
                        }
                    }
                }
                val localDirectoryData = ContactData(categories, keys)
                trySend(Resource.Success(localDirectoryData))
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
