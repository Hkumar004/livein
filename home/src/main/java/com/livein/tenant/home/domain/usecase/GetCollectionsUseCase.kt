package com.livein.tenant.home.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.CollectionsData
import com.livein.tenant.home.domain.repository.CollectionsRepository
import kotlinx.coroutines.flow.Flow

class GetCollectionsUseCase(private val repository: CollectionsRepository) {
    operator fun invoke(societyId: String): Flow<Resource<CollectionsData>> =
        repository.getCollections(societyId)
}
