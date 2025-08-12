package com.livein.tenant.services.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.ServiceRequest
import kotlinx.coroutines.flow.Flow

interface ServicesRepository {
    fun getServiceRequests(societyId: String,flatDetails: String): Flow<Resource<List<ServiceRequest>>>
    suspend fun saveServiceRequest(societyId: String, requestData: Map<String, Any>): Resource<Boolean>
}
