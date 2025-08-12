package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.Announcement
import com.livein.tenant.home.data.model.Bill
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.data.repository.impl.AnnouncementRepositoryImpl
import com.livein.tenant.home.data.repository.impl.BillRepositoryImpl
import com.livein.tenant.home.data.repository.impl.PostRepositoryImpl
import com.livein.tenant.home.domain.usecase.GetAnnouncementsUseCase
import com.livein.tenant.home.domain.usecase.GetUnpaidBillsUseCase
import com.livein.tenant.home.domain.usecase.GetPostsUseCase
import com.livein.tenant.home.domain.usecase.AddCommentUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class HomeTabViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {

    private val announcementsRepository = AnnouncementRepositoryImpl()
    private val billsRepository = BillRepositoryImpl()
    private val postsRepository = PostRepositoryImpl()

    private val getAnnouncementsUseCase = GetAnnouncementsUseCase(announcementsRepository)
    private val getUnpaidBillsUseCase = GetUnpaidBillsUseCase(billsRepository)
    private val getPostsUseCase = GetPostsUseCase(postsRepository)
    private val addCommentUseCase = AddCommentUseCase(postsRepository)

    private val _announcements = MutableStateFlow<Resource<List<Announcement>>>(Resource.Loading)
    val announcements: StateFlow<Resource<List<Announcement>>> = _announcements

    private val _unpaidBills = MutableStateFlow<Resource<List<Bill>>>(Resource.Loading)
    val unpaidBills: StateFlow<Resource<List<Bill>>> = _unpaidBills

    private val _posts = MutableStateFlow<Resource<List<Post>>>(Resource.Loading)
    val posts: StateFlow<Resource<List<Post>>> = _posts

    private val SCROLL_KEY = "scroll_state_home"

    var scrollY: Int
        get() = savedStateHandle.get<Int>(SCROLL_KEY) ?: 0
        set(value) = savedStateHandle.set(SCROLL_KEY, value)

    fun fetchAnnouncements(societyId: String) {
        viewModelScope.launch {
            getAnnouncementsUseCase(societyId).collect { resource ->
                _announcements.value = resource
            }
        }
    }

    fun fetchUnpaidBills(userId: String) {
        viewModelScope.launch {
            getUnpaidBillsUseCase(userId).collect { resource ->
                _unpaidBills.value = resource
            }
        }
    }

    fun fetchPosts(societyId: String) {
        viewModelScope.launch {
            getPostsUseCase(societyId).collect { resource ->
                _posts.value = resource
            }
        }
    }

    fun addComment(societyId: String, postId: String, comment: Comment, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = addCommentUseCase(societyId, postId, comment)
            onResult(result)
        }
    }
}
