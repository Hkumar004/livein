package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetShopForOwnerUseCase
import com.livein.tenant.shops.domain.usecase.GetProductsForShopUseCase
import com.livein.tenant.shops.domain.usecase.DeleteProductUseCase
import com.livein.tenant.shops.domain.usecase.DeleteShopUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ShopDetailsOwnerViewModel : ViewModel() {

    // Direct instantiation as per existing project pattern
    private val repository = ShopRepositoryImpl()
    private val getShopForOwnerUseCase = GetShopForOwnerUseCase(repository)
    private val getProductsForShopUseCase = GetProductsForShopUseCase(repository)
    private val deleteProductUseCase = DeleteProductUseCase(repository)
    private val deleteShopUseCase = DeleteShopUseCase(repository)
    private val auth = FirebaseAuth.getInstance()

    private val _shopDetails = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shopDetails: StateFlow<Resource<Shop>> = _shopDetails

    private val _products = MutableStateFlow<Resource<List<Product>>>(Resource.Loading)
    val products: StateFlow<Resource<List<Product>>> = _products

    private val _deleteResult = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val deleteResult: StateFlow<Resource<Unit>> = _deleteResult

    private val _deleteShopResult = MutableStateFlow<Resource<Unit>?>(null)
    val deleteShopResult: StateFlow<Resource<Unit>?> = _deleteShopResult

    init {
        loadShopDetails()
    }

    private fun loadShopDetails() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            viewModelScope.launch {
                getShopForOwnerUseCase(currentUser.uid).collect { resource ->
                    _shopDetails.value = resource
                    
                    // If shop is successfully loaded, load products
                    if (resource is Resource.Success) {
                        loadProducts(resource.data.shopId)
                    }
                }
            }
        } else {
            _shopDetails.value = Resource.Error("User not logged in")
        }
    }

    private fun loadProducts(shopId: String) {
        viewModelScope.launch {
            getProductsForShopUseCase(shopId).collect { resource ->
                _products.value = resource
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            _deleteResult.value = Resource.Loading
            val result = deleteProductUseCase(product)
            _deleteResult.value = result
            
            // Refresh the products list after successful deletion
            if (result is Resource.Success) {
                val shopResource = _shopDetails.value
                if (shopResource is Resource.Success) {
                    loadProducts(shopResource.data.shopId)
                }
            }
        }
    }

    fun deleteShop() {
        viewModelScope.launch {
            val shopResource = _shopDetails.value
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
