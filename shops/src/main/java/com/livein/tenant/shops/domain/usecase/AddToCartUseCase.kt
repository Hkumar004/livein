package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.domain.repository.ShopRepository

class AddToCartUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(product: Product, quantity: Int): Resource<Unit> {
        return repository.addToCart(product, quantity)
    }
}
