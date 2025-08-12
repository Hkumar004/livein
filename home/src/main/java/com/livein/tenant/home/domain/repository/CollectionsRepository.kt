package com.livein.tenant.home.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.CollectionsData
import kotlinx.coroutines.flow.Flow

interface CollectionsRepository {
    fun getCollections(societyId: String): Flow<Resource<CollectionsData>>
}
