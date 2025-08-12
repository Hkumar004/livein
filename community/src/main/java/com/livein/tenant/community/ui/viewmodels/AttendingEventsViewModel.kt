package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.data.repository.impl.EventRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetAttendingEventsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AttendingEventsViewModel : ViewModel() {

    // Direct instantiation as in your HomeTabViewModel
    private val eventRepository = EventRepositoryImpl()
    private val getAttendingEventsUseCase = GetAttendingEventsUseCase(eventRepository)

    private val _attendingEvents = MutableStateFlow<Resource<List<Event>>>(Resource.Loading)
    val attendingEvents: StateFlow<Resource<List<Event>>> = _attendingEvents

    fun fetchAttendingEvents(societyId: String, userId: String) {
        viewModelScope.launch {
            getAttendingEventsUseCase(societyId, userId).collect { resource ->
                _attendingEvents.value = resource
            }
        }
    }
}
