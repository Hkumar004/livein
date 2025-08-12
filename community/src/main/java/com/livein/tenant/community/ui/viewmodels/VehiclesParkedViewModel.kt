package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.community.data.model.VehicleEntriesData
import com.livein.tenant.community.data.repository.impl.VehicleEntriesRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetVehicleEntriesUseCase
import com.livein.tenant.community.domain.usecase.UpdateVehicleStatusUseCase
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class VehiclesParkedViewModel : ViewModel() {

    private val repository = VehicleEntriesRepositoryImpl()
    private val getVehicleEntriesUseCase = GetVehicleEntriesUseCase(repository)
    private val updateVehicleStatusUseCase = UpdateVehicleStatusUseCase(repository)

    private val _vehicleEntriesData = MutableStateFlow<Resource<VehicleEntriesData>>(Resource.Loading)
    val vehicleEntriesData: StateFlow<Resource<VehicleEntriesData>> = _vehicleEntriesData

    fun fetchVehicleEntries(societyId: String) {
        viewModelScope.launch {
            getVehicleEntriesUseCase(societyId).collect { resource ->
                _vehicleEntriesData.value = resource
            }
        }
    }

    fun updateVehicleStatus(societyId: String, vehicleId: String, newStatus: String, onResult: (Resource<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = updateVehicleStatusUseCase(societyId, vehicleId, newStatus)
            onResult(result)
        }
    }
}
