package com.livein.tenant.bookings.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.bookings.domain.repository.BookingsRepository
import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BookingsRepositoryImpl : BookingsRepository {
    override fun getFacilities(societyId: String): Flow<Resource<List<Facility>>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("facilities").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val facilities = mutableListOf<Facility>()
                snapshot.children.forEach { facilitySnapshot ->
                    val facilityId = facilitySnapshot.key ?: return@forEach
                    facilitySnapshot.getValue(Facility::class.java)?.let { facility ->
                        facilities.add(facility.copy(facilityId = facilityId))
                    }
                }
                trySend(Resource.Success(facilities))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun getUnavailableDates(societyId: String, facilityId: String): Resource<Set<Long>> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("facilities")
                .child(societyId)
                .child(facilityId)
                .child("bookings")
            val snapshot = ref.get().await()
            val unavailableDates = mutableSetOf<Long>()
            snapshot.children.forEach { userSnapshot ->
                userSnapshot.children.forEach { bookingSnapshot ->
                    val dateStr = bookingSnapshot.child("date").value as? String
                    val status = bookingSnapshot.child("status").value as? String
                    if (!dateStr.isNullOrEmpty() && status == "booked") {
                        // Convert the date string (ISO format) to epoch days.
                        val date = java.time.LocalDate.parse(dateStr, java.time.format.DateTimeFormatter.ISO_DATE)
                        unavailableDates.add(date.toEpochDay())
                    }
                }
            }
            Resource.Success(unavailableDates)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error fetching unavailable dates", e)
        }
    }

    override suspend fun saveBooking(
        societyId: String,
        facilityId: String,
        userId: String,
        bookingData: Map<String, String>
    ): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("facilities")
                .child(societyId)
                .child(facilityId)
                .child("bookings")
                .child(userId)
                .push()
            ref.setValue(bookingData).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error saving booking", e)
        }
    }
}
