package com.livein.tenant.community.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Event
import kotlinx.coroutines.flow.Flow

interface EventRepository {
    fun getEvents(societyId: String): Flow<Resource<List<Event>>>
    fun getEventDetails(societyId: String, eventId: String): Flow<Resource<Event>>
    suspend fun markEventInterested(societyId: String, eventId: String, userId: String): Resource<Boolean>
}
