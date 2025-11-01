package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.domain.repository.ShopRepository
import kotlinx.coroutines.flow.Flow

class GetProductsForShopUseCase(private val repository: ShopRepository) {
    operator fun invoke(shopId: String) = repository.getProductsForShop(shopId)
}
