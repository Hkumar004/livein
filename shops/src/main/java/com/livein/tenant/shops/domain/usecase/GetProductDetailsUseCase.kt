package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.domain.repository.ShopRepository
import javax.inject.Inject

class GetProductDetailsUseCase @Inject constructor(private val repo: ShopRepository) {
    operator fun invoke(shopId: String, productId: String) = repo.getProductDetails(shopId, productId)
}
