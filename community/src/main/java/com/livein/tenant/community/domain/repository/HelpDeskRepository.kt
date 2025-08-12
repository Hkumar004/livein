package com.livein.tenant.community.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import kotlinx.coroutines.flow.Flow

interface HelpDeskRepository {
    fun getHelpDeskContacts(societyId: String): Flow<Resource<List<Contact>>>
}
