package com.livein.tenant.services.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.Bill
import com.livein.tenant.services.domain.repository.BillsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GetPaidBillsUseCase(private val repository: BillsRepository) {
    operator fun invoke(userId: String, billType: String): Flow<Resource<List<Bill>>> {
        return repository.getBills(userId).map { resource ->
            when (resource) {
                is Resource.Success -> {
                    val filtered = resource.data.filter { it.type.equals(billType, ignoreCase = true) && it.is_paid }
                    Resource.Success(filtered)
                }
                else -> resource
            }
        }
    }
}
