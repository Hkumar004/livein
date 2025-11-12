package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.domain.repository.ShopRepository

class ClearCartUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(): Resource<Unit> {
        return repository.clearCart()
    }
}

