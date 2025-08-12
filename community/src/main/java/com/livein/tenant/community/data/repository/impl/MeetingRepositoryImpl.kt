package com.livein.tenant.community.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Meeting
import com.livein.tenant.community.domain.repository.MeetingRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class MeetingRepositoryImpl : MeetingRepository {
    override fun getMeetings(societyId: String): Flow<Resource<List<Meeting>>> = callbackFlow {
        // Emit a loading state immediately
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("meetings").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<Meeting>()
                snapshot.children.forEach { child ->
                    child.getValue(Meeting::class.java)?.let { meeting ->
                        val meetingId = child.key ?: ""
                        list.add(meeting.copy(id = meetingId))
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

    override fun toggleAttendance(societyId: String, meetingId: String, userId: String): Flow<Resource<Boolean>> = callbackFlow {
        trySend(Resource.Loading)

        val attendeeRef = FirebaseDatabase.getInstance().getReference("meetings")
            .child(societyId)
            .child(meetingId)
            .child("attendees")
            .child(userId)

        // Check if user is already attending
        attendeeRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    // User is already attending, so remove them
                    attendeeRef.removeValue()
                        .addOnSuccessListener {
                            trySend(Resource.Success(true))
                        }
                        .addOnFailureListener { exception ->
                            trySend(Resource.Error(exception.message ?: "Unknown error", exception))
                        }
                } else {
                    // User is not attending, so add them
                    attendeeRef.setValue(userId)
                        .addOnSuccessListener {
                            trySend(Resource.Success(true))
                        }
                        .addOnFailureListener { exception ->
                            trySend(Resource.Error(exception.message ?: "Unknown error", exception))
                        }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
            }
        })

        awaitClose()
    }
}
