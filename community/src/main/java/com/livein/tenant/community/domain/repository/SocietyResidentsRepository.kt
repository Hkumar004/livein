package com.livein.tenant.community.domain.repository

import com.livein.tenant.community.data.model.SocietyResidentsData
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

interface SocietyResidentsRepository {
    fun getSocietyResidents(societyId: String): Flow<Resource<SocietyResidentsData>>
}
