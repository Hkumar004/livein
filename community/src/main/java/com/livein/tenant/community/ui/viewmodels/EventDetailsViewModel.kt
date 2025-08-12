package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.data.repository.impl.EventRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetEventDetailsUseCase
import com.livein.tenant.community.domain.usecase.MarkEventInterestedUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class EventDetailsViewModel : ViewModel() {

    private val repository = EventRepositoryImpl()
    private val getEventDetailsUseCase = GetEventDetailsUseCase(repository)
    private val markEventInterestedUseCase = MarkEventInterestedUseCase(repository)

    private val _eventDetails = MutableStateFlow<Resource<Event>>(Resource.Loading)
    val eventDetails: StateFlow<Resource<Event>> = _eventDetails

    fun fetchEventDetails(societyId: String, eventId: String) {
        viewModelScope.launch {
            getEventDetailsUseCase(societyId, eventId).collect { resource ->
                _eventDetails.value = resource
            }
        }
    }

    fun markInterested(societyId: String, eventId: String, userId: String, onResult: (Resource<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = markEventInterestedUseCase(societyId, eventId, userId)
            onResult(result)
        }
    }
}
