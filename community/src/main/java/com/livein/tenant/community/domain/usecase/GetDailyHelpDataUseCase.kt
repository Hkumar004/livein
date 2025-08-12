package com.livein.tenant.community.domain.usecase

import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.domain.repository.DailyHelpRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class GetDailyHelpDataUseCase(private val repository: DailyHelpRepository) {
    operator fun invoke(societyId: String): Flow<Resource<ContactData>> =
        repository.getDailyHelpData(societyId)
}
