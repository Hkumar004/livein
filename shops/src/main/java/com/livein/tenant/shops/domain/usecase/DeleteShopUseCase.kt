package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.domain.repository.ShopRepository
import javax.inject.Inject

class DeleteShopUseCase @Inject constructor(
    private val repository: ShopRepository
) {
    suspend operator fun invoke(shopId: String) = repository.deleteShop(shopId)
}

