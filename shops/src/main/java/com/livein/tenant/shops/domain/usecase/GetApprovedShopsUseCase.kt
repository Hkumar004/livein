package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.domain.repository.ShopRepository
import javax.inject.Inject

class GetApprovedShopsUseCase @Inject constructor(private val repo: ShopRepository) {
    operator fun invoke() = repo.getApprovedShops()
}
