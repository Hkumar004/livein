package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.domain.repository.EventRepository
import kotlinx.coroutines.flow.Flow

class GetEventsUseCase(private val repository: EventRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Event>>> =
        repository.getEvents(societyId)
}
