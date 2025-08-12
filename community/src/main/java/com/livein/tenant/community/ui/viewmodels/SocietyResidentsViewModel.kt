package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.community.data.model.SocietyResidentsData
import com.livein.tenant.community.data.repository.impl.SocietyResidentsRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetSocietyResidentsUseCase
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SocietyResidentsViewModel : ViewModel() {

    private val repository = SocietyResidentsRepositoryImpl()
    private val getSocietyResidentsUseCase = GetSocietyResidentsUseCase(repository)

    private val _residentsData = MutableStateFlow<Resource<SocietyResidentsData>>(Resource.Loading)
    val residentsData: StateFlow<Resource<SocietyResidentsData>> = _residentsData

    fun fetchSocietyResidents(societyId: String) {
        viewModelScope.launch {
            getSocietyResidentsUseCase(societyId).collect { resource ->
                _residentsData.value = resource
            }
        }
    }
}
