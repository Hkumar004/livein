package com.livein.tenant.polls.domain.usecase

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.polls.domain.repository.PollsRepository

class UpdatePollVoteUseCase(private val repository: PollsRepository) {
    suspend operator fun invoke(
        societyId: String,
        pollId: String,
        optionId: String,
        userId: String
    ): Resource<Boolean> = repository.updatePollVote(societyId, pollId, optionId, userId)
}
