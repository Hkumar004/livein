package com.livein.tenant.polls.domain.repository

import com.livein.tenant.core.utils.Resource
import com.livein.tenant.polls.data.model.Poll
import kotlinx.coroutines.flow.Flow

interface PollsRepository {
    fun getPolls(societyId: String): Flow<Resource<List<Poll>>>
    suspend fun updatePollVote(
        societyId: String,
        pollId: String,
        optionId: String,
        userId: String
    ): Resource<Boolean>
}
