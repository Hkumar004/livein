package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.domain.repository.ShopRepository

class RemoveFromCartUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(productId: String): Resource<Unit> {
        return repository.removeFromCart(productId)
    }
}
