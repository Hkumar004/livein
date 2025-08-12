package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.domain.repository.EventRepository
import kotlinx.coroutines.flow.Flow

class GetEventDetailsUseCase(private val repository: EventRepository) {
    operator fun invoke(societyId: String, eventId: String): Flow<Resource<Event>> =
        repository.getEventDetails(societyId, eventId)
}
