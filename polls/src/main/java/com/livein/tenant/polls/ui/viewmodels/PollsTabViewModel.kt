package com.livein.tenant.polls.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.data.repository.impl.PollsRepositoryImpl
import com.livein.tenant.polls.domain.usecase.GetPollsUseCase
import com.livein.tenant.polls.domain.usecase.UpdatePollVoteUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PollsTabViewModel : ViewModel() {

    private val repository = PollsRepositoryImpl()
    private val getPollsUseCase = GetPollsUseCase(repository)
    private val updatePollVoteUseCase = UpdatePollVoteUseCase(repository)

    private val _polls = MutableStateFlow<Resource<List<Poll>>>(Resource.Loading)
    val polls: StateFlow<Resource<List<Poll>>> = _polls

    fun fetchPolls(societyId: String) {
        viewModelScope.launch {
            getPollsUseCase(societyId).collect { resource ->
                _polls.value = resource
            }
        }
    }

    fun updatePollVote(societyId: String, pollId: String, optionId: String, userId: String, onResult: (Resource<Boolean>) -> Unit) {
        viewModelScope.launch {
            val result = updatePollVoteUseCase(societyId, pollId, optionId, userId)
            onResult(result)
        }
    }
}
