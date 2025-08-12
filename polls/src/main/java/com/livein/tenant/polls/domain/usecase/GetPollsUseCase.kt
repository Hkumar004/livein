package com.livein.tenant.polls.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.domain.repository.PollsRepository
import kotlinx.coroutines.flow.Flow

class GetPollsUseCase(private val repository: PollsRepository) {
    operator fun invoke(societyId: String): Flow<Resource<List<Poll>>> =
        repository.getPolls(societyId)
}
