package com.livein.tenant.shops.domain.usecase

import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.domain.repository.ShopRepository
import javax.inject.Inject

class UpdateOrderStatusUseCase @Inject constructor(private val repo: ShopRepository) {
    suspend operator fun invoke(order: Order, newStatus: String) = repo.updateOrderStatus(order, newStatus)
}

