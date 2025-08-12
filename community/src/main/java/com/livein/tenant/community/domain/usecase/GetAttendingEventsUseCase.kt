package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.domain.repository.EventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class GetAttendingEventsUseCase(private val repository: EventRepository) {
    operator fun invoke(societyId: String, userId: String): Flow<Resource<List<Event>>> {
        return repository.getEvents(societyId).map { resource ->
            when (resource) {
                is Resource.Loading -> Resource.Loading
                is Resource.Success -> {
                    // Filter events where the current user is attending
                    val filtered = resource.data.filter { it.attendees.contains(userId) }
                    Resource.Success(filtered)
                }
                is Resource.Error -> resource
            }
        }
    }
}
