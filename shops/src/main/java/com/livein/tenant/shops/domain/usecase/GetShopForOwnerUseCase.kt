package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.domain.repository.ShopRepository
import kotlinx.coroutines.flow.Flow

class GetShopForOwnerUseCase(private val repository: ShopRepository) {
    operator fun invoke(ownerId: String) = repository.getShopForOwner(ownerId)
}
