package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.CollectionsData
import com.livein.tenant.home.domain.usecase.GetCollectionsUseCase
import com.livein.tenant.home.data.repository.impl.CollectionRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CollectionsViewModel : ViewModel() {
    // In a real-world project, use dependency injection (Hilt, etc.)
    private val repository = CollectionRepositoryImpl()
    private val getCollectionsUseCase = GetCollectionsUseCase(repository)

    private val _collectionsData = MutableStateFlow<Resource<CollectionsData>>(Resource.Loading)
    val collectionsData: StateFlow<Resource<CollectionsData>> = _collectionsData

    fun fetchCollections(societyId: String) {
        viewModelScope.launch {
            getCollectionsUseCase(societyId).collect { resource ->
                _collectionsData.value = resource
            }
        }
    }
}
