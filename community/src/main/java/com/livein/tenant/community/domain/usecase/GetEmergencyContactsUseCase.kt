package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.domain.repository.EmergencyNumbersRepository
import kotlinx.coroutines.flow.Flow

class GetEmergencyContactsUseCase(private val repository: EmergencyNumbersRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Contact>>> =
        repository.getEmergencyContacts(societyId)
}
