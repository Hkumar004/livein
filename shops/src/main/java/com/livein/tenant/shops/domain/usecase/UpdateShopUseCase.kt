package com.livein.tenant.shops.domain.usecase

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.domain.repository.ShopRepository
import kotlinx.coroutines.flow.Flow

class UpdateShopUseCase(private val repository: ShopRepository) {
    suspend operator fun invoke(shop: Shop, imageUri: Uri? = null): Resource<Unit> {
        return repository.updateShop(shop, imageUri)
    }
}
