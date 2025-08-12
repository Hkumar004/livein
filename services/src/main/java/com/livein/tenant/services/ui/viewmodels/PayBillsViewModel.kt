package com.livein.tenant.services.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.Bill
import com.livein.tenant.services.data.repository.impl.BillsRepositoryImpl
import com.livein.tenant.services.domain.usecase.GetPaidBillsUseCase
import com.livein.tenant.services.domain.usecase.GetUnpaidBillsUseCase
import com.livein.tenant.services.domain.usecase.UpdateBillPaymentUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PayBillsViewModel : ViewModel() {

    private val repository = BillsRepositoryImpl()
    private val getUnpaidBillsUseCase = GetUnpaidBillsUseCase(repository)
    private val getPaidBillsUseCase = GetPaidBillsUseCase(repository)
    private val updateBillPaymentUseCase = UpdateBillPaymentUseCase(repository)

    private val _unpaidBills = MutableStateFlow<Resource<List<Bill>>>(Resource.Loading)
    val unpaidBills: StateFlow<Resource<List<Bill>>> = _unpaidBills

    private val _paidBills = MutableStateFlow<Resource<List<Bill>>>(Resource.Loading)
    val paidBills: StateFlow<Resource<List<Bill>>> = _paidBills

    fun fetchUnpaidBills(userId: String, billType: String) {
        viewModelScope.launch {
            getUnpaidBillsUseCase(userId, billType).collect { resource ->
                _unpaidBills.value = resource
            }
        }
    }

    fun fetchPaidBills(userId: String, billType: String) {
        viewModelScope.launch {
            getPaidBillsUseCase(userId, billType).collect { resource ->
                _paidBills.value = resource
            }
        }
    }

    fun updateBillPayment(userId: String, type: String, month: String, updateMap: Map<String, Any>, onResult: (Resource<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = updateBillPaymentUseCase(userId, type, month, updateMap)
            onResult(result)
        }
    }

    fun updateBillTransferDetails(userId: String, type: String, month: String, updateMap: Map<String, Any>) {
        viewModelScope.launch {
            updateBillPaymentUseCase(userId, type, month, updateMap)
        }
    }
}
