package com.livein.tenant.community.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.data.model.Meeting
import com.livein.tenant.community.data.repository.impl.EventRepositoryImpl
import com.livein.tenant.community.data.repository.impl.MeetingRepositoryImpl
import com.livein.tenant.community.domain.usecase.GetEventsUseCase
import com.livein.tenant.community.domain.usecase.GetMeetingsUseCase
import com.livein.tenant.community.domain.usecase.ToggleMeetingAttendanceUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CommunityTabViewModel : ViewModel() {

    private val meetingRepository = MeetingRepositoryImpl()
    private val eventRepository = EventRepositoryImpl()

    private val getMeetingsUseCase = GetMeetingsUseCase(meetingRepository)
    private val getEventsUseCase = GetEventsUseCase(eventRepository)
    private val toggleMeetingAttendanceUseCase = ToggleMeetingAttendanceUseCase(meetingRepository)

    private val _meetings = MutableStateFlow<Resource<List<Meeting>>>(Resource.Loading)
    val meetings: StateFlow<Resource<List<Meeting>>> = _meetings

    private val _events = MutableStateFlow<Resource<List<Event>>>(Resource.Loading)
    val events: StateFlow<Resource<List<Event>>> = _events

    private val _attendanceStatus = MutableStateFlow<Resource<Boolean>>(Resource.Loading)
    val attendanceStatus: StateFlow<Resource<Boolean>> = _attendanceStatus

    fun fetchMeetings(societyId: String) {
        viewModelScope.launch {
            getMeetingsUseCase(societyId).collect { resource ->
                _meetings.value = resource
            }
        }
    }

    fun fetchEvents(societyId: String) {
        viewModelScope.launch {
            getEventsUseCase(societyId).collect { resource ->
                _events.value = resource
            }
        }
    }

    fun toggleMeetingAttendance(societyId: String, meetingId: String, userId: String) {
        viewModelScope.launch {
            toggleMeetingAttendanceUseCase(societyId, meetingId, userId).collect { result ->
                _attendanceStatus.value = result
                if (result is Resource.Success) {
                    // Refresh meetings list to reflect updated attendance
                    fetchMeetings(societyId)
                }
            }
        }
    }
}
