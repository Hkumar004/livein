package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.data.repository.impl.EmergencyNumbersRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetEmergencyContactsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class EmergencyNumbersViewModel : ViewModel() {

    // Instantiate the repository and use case (like in Home module)
    private val repository = EmergencyNumbersRepositoryImpl()
    private val getEmergencyContactsUseCase = GetEmergencyContactsUseCase(repository)

    private val _contacts = MutableStateFlow<Resource<List<Contact>>>(Resource.Loading)
    val contacts: StateFlow<Resource<List<Contact>>> = _contacts

    fun fetchEmergencyContacts(societyId: String) {
        viewModelScope.launch {
            getEmergencyContactsUseCase(societyId).collect { resource ->
                _contacts.value = resource
            }
        }
    }
}
