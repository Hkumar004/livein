package com.livein.tenant.shops.domain.usecase

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.domain.repository.ShopRepository

class AddProductUseCase(private val repository: ShopRepository) {
    // Returns productId
    // imageUri is OPTIONAL - if null, product will be created without an image.
    suspend operator fun invoke(product: Product, imageUri: Uri?) = repository.addProduct(product, imageUri)
}
