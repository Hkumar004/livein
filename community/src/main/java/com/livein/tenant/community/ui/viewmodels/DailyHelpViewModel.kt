package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.data.repository.impl.DailyHelpRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetDailyHelpDataUseCase
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class DailyHelpViewModel : ViewModel() {

    private val repository = DailyHelpRepositoryImpl()
    private val getDailyHelpDataUseCase = GetDailyHelpDataUseCase(repository)

    private val _contactData = MutableStateFlow<Resource<ContactData>>(Resource.Loading)
    val contactData: StateFlow<Resource<ContactData>> = _contactData

    fun fetchDailyHelpData(societyId: String) {
        viewModelScope.launch {
            getDailyHelpDataUseCase(societyId).collect { resource ->
                _contactData.value = resource
            }
        }
    }
}
