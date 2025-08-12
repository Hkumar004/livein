package com.livein.tenant.community.domain.repository

import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

interface LocalDirectoryRepository {
    fun getLocalDirectoryData(societyId: String): Flow<Resource<ContactData>>
}
