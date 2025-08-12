package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.data.repository.impl.HelpDeskRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetHelpDeskContactsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HelpDeskViewModel : ViewModel() {

    // Direct instantiation as per your Home module style.
    private val repository = HelpDeskRepositoryImpl()
    private val getHelpDeskContactsUseCase = GetHelpDeskContactsUseCase(repository)

    private val _contacts = MutableStateFlow<Resource<List<Contact>>>(Resource.Loading)
    val contacts: StateFlow<Resource<List<Contact>>> = _contacts

    fun fetchHelpDeskContacts(societyId: String) {
        viewModelScope.launch {
            getHelpDeskContactsUseCase(societyId).collect { resource ->
                _contacts.value = resource
            }
        }
    }
}
