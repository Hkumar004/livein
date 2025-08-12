package com.livein.tenant.home.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.ExpensesData
import com.livein.tenant.home.domain.repository.ExpensesRepository
import kotlinx.coroutines.flow.Flow

class GetExpensesUseCase(private val repository: ExpensesRepository) {
    operator fun invoke(societyId: String): Flow<Resource<ExpensesData>> =
        repository.getExpenses(societyId)
}
