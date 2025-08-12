package com.livein.tenant.home.data.repository.impl

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Announcement
import com.livein.tenant.home.domain.repository.AnnouncementsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class AnnouncementRepositoryImpl : AnnouncementsRepository {
    override fun getAnnouncements(societyId: String): Flow<Resource<List<Announcement>>> = callbackFlow {
        // Emit a loading state immediately
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("announcements").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Announcement>()
                snapshot.children.forEach { child ->
                    child.getValue(Announcement::class.java)?.let { list.add(it) }
                }
                trySend(Resource.Success(list))
            }
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
                trySend(Resource.Error(error.message, error.toException()))
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

}
