package com.livein.tenant.shops.ui.viewmodels

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.AddProductUseCase
import com.livein.tenant.shops.domain.usecase.UpdateProductUseCase
import com.livein.tenant.shops.domain.usecase.GetProductDetailsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AddEditProductViewModel : ViewModel() {

    // Direct instantiation as per existing project pattern
    private val repository = ShopRepositoryImpl()
    private val addProductUseCase = AddProductUseCase(repository)
    private val updateProductUseCase = UpdateProductUseCase(repository)
    private val getProductDetailsUseCase = GetProductDetailsUseCase(repository)

    private val _saveResult = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val saveResult: StateFlow<Resource<Unit>> = _saveResult

    private val _productDetails = MutableStateFlow<Resource<Product>>(Resource.Success(Product()))
    val productDetails: StateFlow<Resource<Product>> = _productDetails

    private var isInitialState = true

    fun fetchProductDetails(shopId: String, productId: String) {
        viewModelScope.launch {
            getProductDetailsUseCase(shopId, productId).collect { resource ->
                _productDetails.value = resource
            }
        }
    }

    fun saveProduct(
        shopId: String,
        existingProduct: Product?,
        name: String,
        description: String,
        price: String,
        imageUri: Uri?
    ) {
        // Validation
        if (name.isBlank()) {
            _saveResult.value = Resource.Error("Product name is required")
            return
        }

        if (description.isBlank()) {
            _saveResult.value = Resource.Error("Product description is required")
            return
        }

        val priceValue = try {
            price.toDouble()
        } catch (e: NumberFormatException) {
            _saveResult.value = Resource.Error("Please enter a valid price")
            return
        }

        if (priceValue <= 0) {
            _saveResult.value = Resource.Error("Price must be greater than 0")
            return
        }

        if (imageUri == null && existingProduct == null) {
            _saveResult.value = Resource.Error("Please select a product image")
            return
        }

        viewModelScope.launch {
            isInitialState = false
            _saveResult.value = Resource.Loading

            val product = Product(
                productId = existingProduct?.productId ?: "",
                shopId = shopId,
                productName = name.trim(),
                productImage = existingProduct?.productImage ?: "",
                description = description.trim(),
                price = priceValue
            )

            val result = if (existingProduct != null) {
                // Update existing product
                updateProductUseCase(product, imageUri)
            } else {
                // Add new product
                addProductUseCase(product, imageUri!!)
            }

            _saveResult.value = result
        }
    }

    fun isInitialState(): Boolean = isInitialState

    fun resetState() {
        isInitialState = true
        _saveResult.value = Resource.Success(Unit)
    }
}
