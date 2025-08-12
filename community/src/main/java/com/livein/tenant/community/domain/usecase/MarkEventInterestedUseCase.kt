package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.domain.repository.EventRepository

class MarkEventInterestedUseCase(private val repository: EventRepository) {
    suspend operator fun invoke(societyId: String, eventId: String, userId: String): Resource<Boolean> =
        repository.markEventInterested(societyId, eventId, userId)
}
