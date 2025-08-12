package com.livein.tenant.community.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.community.data.model.Meeting
import kotlinx.coroutines.flow.Flow

interface MeetingRepository {
    fun getMeetings(societyId: String): Flow<Resource<List<Meeting>>>
    fun toggleAttendance(societyId: String, meetingId: String, userId: String): Flow<Resource<Boolean>>
}
