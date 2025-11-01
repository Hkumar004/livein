package com.livein.tenant.shops.domain.usecase

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.domain.repository.ShopRepository

class UpdateProductUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(product: Product, imageUri: Uri?) = repository.updateProduct(product, imageUri)
}
