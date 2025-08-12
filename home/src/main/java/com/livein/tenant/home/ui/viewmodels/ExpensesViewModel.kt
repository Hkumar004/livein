package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.ExpensesData
import com.livein.tenant.home.domain.usecase.GetExpensesUseCase
import com.livein.tenant.home.data.repository.impl.ExpenseRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ExpensesViewModel : ViewModel() {

    // In a real-world scenario, these dependencies would be injected.
    private val repository = ExpenseRepositoryImpl()
    private val getExpensesUseCase = GetExpensesUseCase(repository)

    private val _expensesData = MutableStateFlow<Resource<ExpensesData>>(Resource.Loading)
    val expensesData: StateFlow<Resource<ExpensesData>> = _expensesData

    fun fetchExpenses(societyId: String) {
        viewModelScope.launch {
            getExpensesUseCase(societyId).collect { resource ->
                _expensesData.value = resource
            }
        }
    }
}
