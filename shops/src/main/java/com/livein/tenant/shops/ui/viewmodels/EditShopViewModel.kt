package com.livein.tenant.shops.ui.viewmodels

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetShopForOwnerUseCase
import com.livein.tenant.shops.domain.usecase.UpdateShopUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class EditShopViewModel : ViewModel() {

    private val repository = ShopRepositoryImpl()
    private val getShopForOwnerUseCase = GetShopForOwnerUseCase(repository)
    private val updateShopUseCase = UpdateShopUseCase(repository)

    private val _shopDetails = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shopDetails: StateFlow<Resource<Shop>> = _shopDetails

    private val _updateResult = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val updateResult: StateFlow<Resource<Unit>> = _updateResult

    private var isInitialState = true

    fun fetchShopDetails(ownerId: String) {
        viewModelScope.launch {
            getShopForOwnerUseCase(ownerId).collect { resource ->
                _shopDetails.value = resource
            }
        }
    }

    fun updateShop(
        shopId: String,
        shopName: String,
        location: String,
        phoneNumber: String,
        imageUri: Uri?
    ) {
        if (shopName.isBlank()) {
            _updateResult.value = Resource.Error("Shop name is required")
            return
        }

        if (location.isBlank()) {
            _updateResult.value = Resource.Error("Shop location is required")
            return
        }

        if (phoneNumber.isBlank()) {
            _updateResult.value = Resource.Error("Phone number is required")
            return
        }

        val shopResource = _shopDetails.value
        if (shopResource !is Resource.Success) {
            _updateResult.value = Resource.Error("Shop details not loaded")
            return
        }

        val existingShop = shopResource.data

        viewModelScope.launch {
            isInitialState = false
            _updateResult.value = Resource.Loading

            val updatedShop = existingShop.copy(
                shopName = shopName.trim(),
                location = location.trim(),
                phoneNumber = phoneNumber.trim()
            )

            val result = updateShopUseCase(updatedShop, imageUri)
            _updateResult.value = result
        }
    }

    fun isInitialState(): Boolean = isInitialState

    fun resetState() {
        isInitialState = true
        _updateResult.value = Resource.Success(Unit)
    }
}
