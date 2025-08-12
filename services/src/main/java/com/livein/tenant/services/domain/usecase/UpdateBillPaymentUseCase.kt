package com.livein.tenant.services.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.domain.repository.BillsRepository

class UpdateBillPaymentUseCase(private val repository: BillsRepository) {
    suspend operator fun invoke(userId: String, type: String, month: String, updateMap: Map<String, Any>): Resource<Boolean> =
        repository.updateBillPayment(userId, type, month, updateMap)
}
