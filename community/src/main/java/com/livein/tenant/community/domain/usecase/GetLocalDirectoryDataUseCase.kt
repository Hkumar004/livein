package com.livein.tenant.community.domain.usecase

import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.domain.repository.LocalDirectoryRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class GetLocalDirectoryDataUseCase(private val repository: LocalDirectoryRepository) {
    operator fun invoke(societyId: String): Flow<Resource<ContactData>> =
        repository.getLocalDirectoryData(societyId)
}
