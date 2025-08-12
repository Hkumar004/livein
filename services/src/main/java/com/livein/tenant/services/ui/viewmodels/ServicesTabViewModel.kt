package com.livein.tenant.services.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.services.data.model.ServiceRequest
import com.livein.tenant.services.data.repository.impl.ServicesRepositoryImpl
import com.livein.tenant.services.domain.usecase.GetServiceRequestsUseCase
import com.livein.tenant.services.domain.usecase.SaveServiceRequestUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ServicesTabViewModel : ViewModel() {

    private val repository = ServicesRepositoryImpl()
    private val getServiceRequestsUseCase = GetServiceRequestsUseCase(repository)
    private val saveServiceRequestUseCase = SaveServiceRequestUseCase(repository)

    private val _serviceRequests = MutableStateFlow<Resource<List<ServiceRequest>>>(Resource.Loading)
    val serviceRequests: StateFlow<Resource<List<ServiceRequest>>> = _serviceRequests

    fun fetchServiceRequests(societyId: String,flatDetails:String) {
        viewModelScope.launch {
            getServiceRequestsUseCase(societyId,flatDetails).collect { resource ->
                _serviceRequests.value = resource
            }
        }
    }

    fun saveServiceRequest(societyId: String, requestData: Map<String, Any>, onResult: (Resource<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = saveServiceRequestUseCase(societyId, requestData)
            onResult(result)
        }
    }
}
