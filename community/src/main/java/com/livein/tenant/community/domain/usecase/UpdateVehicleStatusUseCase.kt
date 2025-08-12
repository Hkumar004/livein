package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.domain.repository.VehicleEntriesRepository

class UpdateVehicleStatusUseCase(private val repository: VehicleEntriesRepository) {
    suspend operator fun invoke(societyId: String, vehicleId: String, newStatus: String): Resource<Boolean> =
        repository.updateVehicleStatus(societyId, vehicleId, newStatus)
}
