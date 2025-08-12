package com.livein.tenant.community.domain.repository

import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

interface DailyHelpRepository {
    fun getDailyHelpData(societyId: String): Flow<Resource<ContactData>>
}
