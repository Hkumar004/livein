package com.livein.tenant.home.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Announcement
import kotlinx.coroutines.flow.Flow

interface AnnouncementsRepository {
    fun getAnnouncements(societyId: String): Flow<Resource<List<Announcement>>>
}
