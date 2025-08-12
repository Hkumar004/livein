package com.livein.tenant.community.domain.repository

import com.livein.tenant.community.data.model.VehicleEntriesData
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

interface VehicleEntriesRepository {
    fun getVehicleEntries(societyId: String): Flow<Resource<VehicleEntriesData>>
    suspend fun updateVehicleStatus(societyId: String, vehicleId: String, newStatus: String): Resource<Boolean>
}
