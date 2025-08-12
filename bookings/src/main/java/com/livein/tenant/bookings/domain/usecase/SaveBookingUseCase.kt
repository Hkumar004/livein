package com.livein.tenant.bookings.domain.usecase

import com.livein.tenant.core.utils.Resource

class SaveBookingUseCase(private val repository: com.livein.tenant.bookings.domain.repository.BookingsRepository) {
    suspend operator fun invoke(
        societyId: String,
        facilityId: String,
        userId: String,
        bookingData: Map<String, String>
    ): Resource<Boolean> = repository.saveBooking(societyId, facilityId, userId, bookingData)
}
