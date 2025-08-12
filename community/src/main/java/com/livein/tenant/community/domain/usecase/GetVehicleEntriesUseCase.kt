package com.livein.tenant.community.domain.usecase

import com.livein.tenant.community.data.model.VehicleEntriesData
import com.livein.tenant.community.domain.repository.VehicleEntriesRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class GetVehicleEntriesUseCase(private val repository: VehicleEntriesRepository) {
    operator fun invoke(societyId: String): Flow<Resource<VehicleEntriesData>> =
        repository.getVehicleEntries(societyId)
}
