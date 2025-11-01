package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.domain.repository.ShopRepository
import javax.inject.Inject

class GetOrdersForShopUseCase @Inject constructor(private val repo: ShopRepository) {
    operator fun invoke(shopId: String) = repo.getOrdersForShop(shopId)
}
