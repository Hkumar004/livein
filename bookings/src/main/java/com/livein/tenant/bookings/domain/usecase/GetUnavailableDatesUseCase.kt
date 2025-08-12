package com.livein.tenant.bookings.domain.usecase

import com.livein.tenant.core.utils.Resource

class GetUnavailableDatesUseCase(private val repository: com.livein.tenant.bookings.domain.repository.BookingsRepository) {
    suspend operator fun invoke(societyId: String, facilityId: String): Resource<Set<Long>> =
        repository.getUnavailableDates(societyId, facilityId)
}
