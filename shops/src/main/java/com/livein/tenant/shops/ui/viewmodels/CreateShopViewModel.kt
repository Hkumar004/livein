package com.livein.tenant.shops.ui.viewmodels

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.CreateShopUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class CreateShopViewModel : ViewModel() {

    // Direct instantiation as per existing project pattern
    private val repository = ShopRepositoryImpl()
    private val createShopUseCase = CreateShopUseCase(repository)

    // FIXED: Initialize with Success(Unit) to show normal state initially
    private val _createShopResult = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val createShopResult: StateFlow<Resource<Unit>> = _createShopResult
    
    private var isInitialState = true

    fun createShop(name: String, location: String, phoneNumber: String, shopType: String, societyId: String, catalogType: String, imageUri: Uri?) {
        // Mark that we're no longer in initial state
        isInitialState = false
        // Reset to Loading first
        _createShopResult.value = Resource.Loading
        
        // Validate input fields
        if (name.isBlank() || location.isBlank() || phoneNumber.isBlank() || catalogType.isBlank()) {
            _createShopResult.value = Resource.Error("Please fill in all fields")
            return
        }

        // Image is now optional - shop can be created without image
        // if (imageUri == null) {
        //     _createShopResult.value = Resource.Error("Please select a shop image")
        //     return
        // }

        // Validate phone number format
        if (!isValidPhoneNumber(phoneNumber)) {
            _createShopResult.value = Resource.Error("Please enter a valid phone number")
            return
        }

        viewModelScope.launch {
            try {
                Log.d("CreateShopViewModel", "Starting shop creation with type: $shopType, societyId: $societyId, catalogType: $catalogType")
                _createShopResult.value = Resource.Loading
                
                val shop = Shop(
                    shopName = name.trim(),
                    location = location.trim(),
                    phoneNumber = phoneNumber.trim(),
                    shopType = shopType,
                    societyId = societyId,
                    catalogType = catalogType.trim()
                )
                
                Log.d("CreateShopViewModel", "Shop data: $shop")
                Log.d("CreateShopViewModel", "Image URI: $imageUri")
                
                val result = createShopUseCase(shop, imageUri)
                Log.d("CreateShopViewModel", "Create shop result: $result")
                
                _createShopResult.value = result
            } catch (e: Exception) {
                Log.e("CreateShopViewModel", "Error creating shop", e)
                _createShopResult.value = Resource.Error("Unexpected error: ${e.message}")
            }
        }
    }

    private fun isValidPhoneNumber(phoneNumber: String): Boolean {
        // Basic phone number validation (10 digits minimum)
        val cleanNumber = phoneNumber.replace(Regex("[^0-9]"), "")
        return cleanNumber.length >= 10
    }

    fun resetState() {
        isInitialState = true
        _createShopResult.value = Resource.Success(Unit)
    }
    
    fun isInitialState(): Boolean = isInitialState
}
