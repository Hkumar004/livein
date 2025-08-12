package com.livein.tenant.services.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.Bill
import kotlinx.coroutines.flow.Flow

interface BillsRepository {
    fun getBills(userId: String): Flow<Resource<List<Bill>>>
    suspend fun updateBillPayment(userId: String, type: String, month: String, updateMap: Map<String, Any>): Resource<Boolean>
}
