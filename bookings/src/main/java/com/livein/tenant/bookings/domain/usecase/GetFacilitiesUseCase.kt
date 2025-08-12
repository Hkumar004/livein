package com.livein.tenant.bookings.domain.usecase

import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.bookings.domain.repository.BookingsRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class GetFacilitiesUseCase(private val repository: BookingsRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Facility>>> =
        repository.getFacilities(societyId)
}
