package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.domain.repository.ShopRepository

class PlaceOrderFromCartUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(
        shopId: String,
        isPreOrder: Boolean = false,
        preOrderDate: Long = 0L,
        preOrderTime: String = "",
        preOrderNote: String = ""
    ): Resource<Unit> {
        return repository.placeOrderFromCart(shopId, isPreOrder, preOrderDate, preOrderTime, preOrderNote)
    }
}
