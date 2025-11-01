package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.domain.repository.ShopRepository
import kotlinx.coroutines.flow.Flow

class GetCartUseCase(private val repository: ShopRepository) {
    operator fun invoke(): Flow<com.livein.tenant.core.utils.Resource<List<CartItem>>> {
        return repository.getCart()
    }
}
