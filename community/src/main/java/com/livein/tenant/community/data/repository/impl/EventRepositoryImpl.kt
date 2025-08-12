package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.domain.repository.EventRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class EventRepositoryImpl : EventRepository {
    override fun getEvents(societyId: String): Flow<Resource<List<Event>>> = callbackFlow {
        // Emit a loading state immediately
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("events").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Event>()
                snapshot.children.forEach { child ->
                    child.getValue(Event::class.java)?.let { event ->
                        val eventId = child.key ?: ""
                        list.add(event.copy(id = eventId))
                    }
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

    override fun getEventDetails(societyId: String, eventId: String): Flow<Resource<Event>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("events")
            .child(societyId).child(eventId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val event = snapshot.getValue(Event::class.java)
                if (event != null) {
                    trySend(Resource.Success(event))
                } else {
                    trySend(Resource.Error("Event not found", null))
                }
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun markEventInterested(societyId: String, eventId: String, userId: String): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("events")
                .child(societyId).child(eventId).child("attendees")
            // Check if user is already in the list:
            val snapshot = ref.get().await()
            val attendees = snapshot.children.mapNotNull { it.key }
            if (attendees.contains(userId)) {
                Resource.Success(false)
            } else {
                ref.child(userId).setValue(userId).await()
                Resource.Success(true)
            }
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error marking interest", e)
        }
    }
}
