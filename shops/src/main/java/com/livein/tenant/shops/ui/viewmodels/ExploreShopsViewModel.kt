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

class ExploreShopsViewModel(
    private val filterType: String = "",
    private val category: String = ""
) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val auth = FirebaseAuth.getInstance()

    private val _shops = MutableStateFlow<Resource<List<Shop>>>(Resource.Loading)
    val shops: StateFlow<Resource<List<Shop>>> = _shops

    private val _userHasShop = MutableStateFlow<Boolean>(false)
    val userHasShop: StateFlow<Boolean> = _userHasShop

    init {
        fetchShops()
        checkUserShop()
    }

    private fun fetchShops() {
        viewModelScope.launch {
            if (filterType.isNotEmpty() && category.isNotEmpty()) {
                // Use new getShops method with filterType and category
                repository.getShops(filterType, category).collectLatest { resource ->
                    _shops.value = resource
                }
            } else if (filterType.isNotEmpty() && category.isEmpty()) {
                // Shop owner flow: Show all shops for the filterType (Local or City)
                val societyId = SharedPrefManager.getString("societyId", "")
                val shopType = when (filterType) {
                    "Local" -> "society_shop"
                    "City" -> "city_shop"
                    else -> "society_shop"
                }
                repository.getApprovedShopsByTypeAndSociety(shopType, societyId).collectLatest { resource ->
                    _shops.value = resource
                }
            } else {
                // Fallback: Fetch all approved shops if no filter/category
                repository.getApprovedShops().collectLatest { resource ->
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
