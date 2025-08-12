package com.livein.tenant.home.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Announcement
import com.livein.tenant.home.domain.repository.AnnouncementsRepository
import kotlinx.coroutines.flow.Flow

class GetAnnouncementsUseCase(private val repository: AnnouncementsRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Announcement>>> =
        repository.getAnnouncements(societyId)
}
