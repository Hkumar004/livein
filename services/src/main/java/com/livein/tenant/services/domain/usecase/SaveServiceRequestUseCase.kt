package com.livein.tenant.services.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.domain.repository.ServicesRepository

class SaveServiceRequestUseCase(private val repository: ServicesRepository) {
    suspend operator fun invoke(societyId: String, requestData: Map<String, Any>): Resource<Boolean> =
        repository.saveServiceRequest(societyId, requestData)
}
