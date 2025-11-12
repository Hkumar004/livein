package com.livein.tenant.shops.domain.usecase

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.domain.repository.ShopRepository

class CreateShopUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(shop: Shop, imageUri: Uri?) = repository.createShop(shop, imageUri)
}
