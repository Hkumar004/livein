package com.livein.tenant.polls.data.repository.impl

import com.google.firebase.database.*
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.data.model.PollOption
import com.livein.tenant.polls.domain.repository.PollsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class PollsRepositoryImpl : PollsRepository {
    override fun getPolls(societyId: String): Flow<Resource<List<Poll>>> = callbackFlow {
        trySend(Resource.Loading)
        val ref = FirebaseDatabase.getInstance().getReference("polls").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val polls = mutableListOf<Poll>()
                snapshot.children.forEach { data ->
                    val pollId = data.key ?: return@forEach
                    val title = data.child("title").getValue(String::class.java) ?: ""
                    val userName = data.child("userName").getValue(String::class.java) ?: ""
                    val publishDate = data.child("publishDate").getValue(String::class.java) ?: ""
                    val publishTime = data.child("publishTime").getValue(String::class.java) ?: ""
                    val endDate = data.child("endDate").getValue(String::class.java) ?: ""
                    val endTime = data.child("endTime").getValue(String::class.java) ?: ""
                    val optionsSnapshot = data.child("options")
                    val options = optionsSnapshot.children.associate { optionData ->
                        val optionId = optionData.key ?: ""
                        val option = optionData.getValue(PollOption::class.java)?.copy(id = optionId)
                        optionId to option!!
                    }
                    val poll = Poll(
                        id = pollId,
                        title = title,
                        userName = userName,
                        publishDate = publishDate,
                        publishTime = publishTime,
                        endDate = endDate,
                        endTime = endTime,
                        options = options
                    )
                    polls.add(poll)
                }
                trySend(Resource.Success(polls))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    override suspend fun updatePollVote(
        societyId: String,
        pollId: String,
        optionId: String,
        userId: String
    ): Resource<Boolean> {
        return try {
            val ref = FirebaseDatabase.getInstance().getReference("polls").child(societyId).child(pollId).child("options")
            // First, remove the user from all options.
            ref.get().await().children.forEach { optionSnapshot ->
                optionSnapshot.child("selected_users").ref.child(userId).removeValue().await()
            }
            // Then add the user to the selected option.
            ref.child(optionId).child("selected_users").child(userId).setValue(userId).await()
            Resource.Success(true)
        } catch (e: Exception) {
            Resource.Error(e.localizedMessage ?: "Error updating vote", e)
        }
    }
}
