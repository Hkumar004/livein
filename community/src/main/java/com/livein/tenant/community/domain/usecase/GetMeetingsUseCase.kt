package com.livein.tenant.community.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Meeting
import com.livein.tenant.community.domain.repository.MeetingRepository
import kotlinx.coroutines.flow.Flow

class GetMeetingsUseCase(private val repository: MeetingRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Meeting>>> =
        repository.getMeetings(societyId)
}
