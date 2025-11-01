package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.domain.repository.ShopRepository

class DeleteProductUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(product: Product) = repository.deleteProduct(product)
}
