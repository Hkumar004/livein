package com.livein.tenant.community.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import kotlinx.coroutines.flow.Flow

interface EmergencyNumbersRepository {
    fun getEmergencyContacts(societyId: String): Flow<Resource<List<Contact>>>
}
