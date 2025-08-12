package com.livein.tenant.bookings.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.bookings.domain.usecase.GetFacilitiesUseCase
import com.livein.tenant.bookings.domain.usecase.GetUnavailableDatesUseCase
import com.livein.tenant.bookings.domain.usecase.SaveBookingUseCase
import com.livein.tenant.bookings.data.repository.impl.BookingsRepositoryImpl
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class BookingsViewModel : ViewModel() {

    // Direct instantiation as per your Home module pattern.
    private val repository = BookingsRepositoryImpl()
    private val getFacilitiesUseCase = GetFacilitiesUseCase(repository)
    private val getUnavailableDatesUseCase = GetUnavailableDatesUseCase(repository)
    private val saveBookingUseCase = SaveBookingUseCase(repository)

    private val _facilities = MutableStateFlow<Resource<List<Facility>>>(Resource.Loading)
    val facilities: StateFlow<Resource<List<Facility>>> = _facilities

    private val _bookingResult = MutableStateFlow<Resource<Boolean>>(Resource.Loading)
    val bookingResult: StateFlow<Resource<Boolean>> = _bookingResult

    fun fetchFacilities(societyId: String) {
        viewModelScope.launch {
            getFacilitiesUseCase(societyId).collect { resource ->
                _facilities.value = resource
            }
        }
    }

    suspend fun getUnavailableDates(societyId: String, facilityId: String): Resource<Set<Long>> {
        return getUnavailableDatesUseCase(societyId, facilityId)
    }

    fun saveBooking(societyId: String, facilityId: String, userId: String, date: String) {
        viewModelScope.launch {
            val bookingData = mapOf("date" to date, "status" to "booked")
            val result = saveBookingUseCase(societyId, facilityId, userId, bookingData)
            _bookingResult.value = result
        }
    }
}
