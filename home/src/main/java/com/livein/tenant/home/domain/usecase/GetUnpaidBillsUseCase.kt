package com.livein.tenant.home.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Bill
import com.livein.tenant.home.domain.repository.BillsRepository
import kotlinx.coroutines.flow.Flow

class GetUnpaidBillsUseCase(private val repository: BillsRepository) {
    operator fun invoke(userId: String): Flow<Resource<List<Bill>>> =
        repository.getUnpaidBills(userId)
}
