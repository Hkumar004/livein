package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.domain.repository.HelpDeskRepository
import kotlinx.coroutines.flow.Flow

class GetHelpDeskContactsUseCase(private val repository: HelpDeskRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Contact>>> =
        repository.getHelpDeskContacts(societyId)
}
