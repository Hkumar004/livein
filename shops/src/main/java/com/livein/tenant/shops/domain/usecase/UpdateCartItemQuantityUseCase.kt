package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.domain.repository.ShopRepository

class UpdateCartItemQuantityUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(productId: String, quantity: Int): Resource<Unit> {
        return repository.updateCartItemQuantity(productId, quantity)
    }
}
