package com.livein.tenant.community.domain.usecase

import com.livein.tenant.community.domain.repository.MeetingRepository
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.Flow

class ToggleMeetingAttendanceUseCase(private val repository: MeetingRepository) {
    operator fun invoke(societyId: String, meetingId: String, userId: String): Flow<Resource<Boolean>> {
        return repository.toggleAttendance(societyId, meetingId, userId)
    }
}
