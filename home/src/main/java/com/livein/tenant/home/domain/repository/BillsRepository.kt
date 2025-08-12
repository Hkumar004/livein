package com.livein.tenant.home.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Bill
import kotlinx.coroutines.flow.Flow

interface BillsRepository {
    fun getUnpaidBills(userId: String): Flow<Resource<List<Bill>>>
}
