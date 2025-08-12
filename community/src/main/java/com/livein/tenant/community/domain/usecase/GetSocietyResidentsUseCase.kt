package com.livein.tenant.community.domain.usecase

import com.livein.tenant.community.data.model.SocietyResidentsData
import com.livein.tenant.community.domain.repository.SocietyResidentsRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class GetSocietyResidentsUseCase(private val repository: SocietyResidentsRepository) {
    operator fun invoke(societyId: String): Flow<Resource<SocietyResidentsData>> =
        repository.getSocietyResidents(societyId)
}
