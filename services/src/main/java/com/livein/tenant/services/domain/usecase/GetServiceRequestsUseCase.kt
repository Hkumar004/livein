package com.livein.tenant.services.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.ServiceRequest
import com.livein.tenant.services.domain.repository.ServicesRepository
import kotlinx.coroutines.flow.Flow

class GetServiceRequestsUseCase(private val repository: ServicesRepository) {
    operator fun invoke(societyId: String,flatDetails: String): Flow<Resource<List<ServiceRequest>>> =
        repository.getServiceRequests(societyId,flatDetails)
}
