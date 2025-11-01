package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetProductsForShopUseCase
import com.livein.tenant.shops.domain.usecase.GetShopDetailsUseCase
import com.livein.tenant.shops.domain.usecase.DeleteShopUseCase
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ProductListViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getShopDetailsUseCase = GetShopDetailsUseCase(repository)
    private val getProductsForShopUseCase = GetProductsForShopUseCase(repository)
    private val deleteShopUseCase = DeleteShopUseCase(repository)
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val shopId = savedStateHandle.get<String>("shopId") ?: ""

    private val _shop = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shop: StateFlow<Resource<Shop>> = _shop

    private val _products = MutableStateFlow<Resource<List<Product>>>(Resource.Loading)
    val products: StateFlow<Resource<List<Product>>> = _products

    private val _deleteShopResult = MutableStateFlow<Resource<Unit>?>(null)
    val deleteShopResult: StateFlow<Resource<Unit>?> = _deleteShopResult

    // Computed property to check if current user is shop owner
    val isShopOwner: Boolean
        get() {
            val currentUser = firebaseAuth.currentUser
            val shopResource = _shop.value
            return if (currentUser != null && shopResource is Resource.Success) {
                shopResource.data.ownerUserId == currentUser.uid
            } else {
                false
            }
        }

    init {
        fetchShopAndProducts()
    }

    private fun fetchShopAndProducts() {
        viewModelScope.launch {
            getShopDetailsUseCase(shopId).collectLatest { shopResource ->
                _shop.value = shopResource
                if (shopResource is Resource.Success) {
                    getProductsForShopUseCase(shopId).collectLatest { productsResource ->
                        _products.value = productsResource
                    }
                }
            }
        }
    }

    fun deleteShop() {
        viewModelScope.launch {
            val shopResource = _shop.value
            if (shopResource is Resource.Success) {
                _deleteShopResult.value = Resource.Loading
                val result = deleteShopUseCase(shopResource.data.shopId)
                _deleteShopResult.value = result
            } else {
                _deleteShopResult.value = Resource.Error("Shop data not available")
            }
        }
    }
}
