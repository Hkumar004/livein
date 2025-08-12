package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.data.repository.impl.LocalDirectoryRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetLocalDirectoryDataUseCase
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LocalDirectoryViewModel : ViewModel() {

    private val repository = LocalDirectoryRepositoryImpl()
    private val getLocalDirectoryDataUseCase = GetLocalDirectoryDataUseCase(repository)

    private val _localDirectoryData = MutableStateFlow<Resource<ContactData>>(Resource.Loading)
    val localDirectoryData: StateFlow<Resource<ContactData>> = _localDirectoryData

    fun fetchLocalDirectoryData(societyId: String) {
        viewModelScope.launch {
            getLocalDirectoryDataUseCase(societyId).collect { resource ->
                _localDirectoryData.value = resource
            }
        }
    }
}
