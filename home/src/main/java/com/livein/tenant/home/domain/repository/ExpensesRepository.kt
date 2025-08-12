package com.livein.tenant.home.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.ExpensesData
import kotlinx.coroutines.flow.Flow

interface ExpensesRepository {
    fun getExpenses(societyId: String): Flow<Resource<ExpensesData>>
}
