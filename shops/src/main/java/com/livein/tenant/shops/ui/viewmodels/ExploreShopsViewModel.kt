package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetApprovedShopsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ExploreShopsViewModel(private val shopType: String? = null) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getApprovedShopsUseCase = GetApprovedShopsUseCase(repository)
    private val auth = FirebaseAuth.getInstance()

    private val _shops = MutableStateFlow<Resource<List<Shop>>>(Resource.Loading)
    val shops: StateFlow<Resource<List<Shop>>> = _shops

    private val _userHasShop = MutableStateFlow<Boolean>(false)
    val userHasShop: StateFlow<Boolean> = _userHasShop

    init {
        fetchApprovedShops()
        checkUserShop()
    }

    private fun fetchApprovedShops() {
        viewModelScope.launch {
            if (shopType != null) {
                // Get societyId for filtering local shops
                val societyId = SharedPrefManager.getString("societyId", "")
                // Fetch shops filtered by type and society (if applicable)
                repository.getApprovedShopsByTypeAndSociety(shopType, societyId).collectLatest { resource ->
                    _shops.value = resource
                }
            } else {
                // Fetch all approved shops
                getApprovedShopsUseCase().collectLatest { resource ->
                    _shops.value = resource
                }
            }
        }
    }

    private fun checkUserShop() {
        viewModelScope.launch {
            val currentUser = auth.currentUser
            if (currentUser != null) {
                repository.getShopForOwner(currentUser.uid).collectLatest { resource ->
                    _userHasShop.value = resource is Resource.Success
                }
            }
        }
    }
}
