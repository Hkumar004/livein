package com.livein.tenant.bookings.domain.repository

import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

interface BookingsRepository {
    fun getFacilities(societyId: String): Flow<Resource<List<Facility>>>
    suspend fun getUnavailableDates(societyId: String, facilityId: String): Resource<Set<Long>>
    suspend fun saveBooking(
        societyId: String,
        facilityId: String,
        userId: String,
        bookingData: Map<String, String>
    ): Resource<Boolean>
}
