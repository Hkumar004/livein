package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetProductDetailsUseCase
import com.livein.tenant.shops.domain.usecase.GetShopDetailsUseCase
import com.livein.tenant.shops.domain.usecase.PlaceOrderUseCase
import com.livein.tenant.shops.domain.usecase.AddToCartUseCase
import com.livein.tenant.shops.domain.usecase.DeleteProductUseCase
import com.google.firebase.auth.FirebaseAuth
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ProductDetailsViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getProductDetailsUseCase = GetProductDetailsUseCase(repository)
    private val getShopDetailsUseCase = GetShopDetailsUseCase(repository)
    private val placeOrderUseCase = PlaceOrderUseCase(repository)
    private val addToCartUseCase = AddToCartUseCase(repository)
    private val deleteProductUseCase = DeleteProductUseCase(repository)
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val shopId = savedStateHandle.get<String>("shopId") ?: ""
    private val productId = savedStateHandle.get<String>("productId") ?: ""

    private val _product = MutableStateFlow<Resource<Product>>(Resource.Loading)
    val product: StateFlow<Resource<Product>> = _product

    private val _shop = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shop: StateFlow<Resource<Shop>> = _shop

    private val _orderStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val orderStatus: StateFlow<Resource<Unit>> = _orderStatus

    private val _cartStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val cartStatus: StateFlow<Resource<Unit>> = _cartStatus

    private val _deleteStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val deleteStatus: StateFlow<Resource<Unit>> = _deleteStatus

    // Computed property to check if current user is shop owner
    val isShopOwner: Boolean
        get() {
            val currentUser = firebaseAuth.currentUser
            val shopResource = _shop.value
            val result = if (currentUser != null && shopResource is Resource.Success) {
                val isOwner = shopResource.data.ownerUserId == currentUser.uid
                Log.d("ProductDetailsViewModel", "Current user: ${currentUser.uid}, Shop owner: ${shopResource.data.ownerUserId}, Is owner: $isOwner")
                isOwner
            } else {
                Log.d("ProductDetailsViewModel", "Current user: ${currentUser?.uid}, Shop resource: $shopResource")
                false
            }
            return result
        }

    init {
        fetchProductDetails()
        fetchShopDetails()
    }

    private fun fetchProductDetails() {
        viewModelScope.launch {
            getProductDetailsUseCase(shopId, productId).collectLatest { resource ->
                _product.value = resource
            }
        }
    }

    private fun fetchShopDetails() {
        viewModelScope.launch {
            getShopDetailsUseCase(shopId).collectLatest { resource ->
                _shop.value = resource
            }
        }
    }

    fun placeOrderInDatabase(
        product: Product, 
        shop: Shop, 
        quantity: Int,
        isPreOrder: Boolean = false,
        preOrderDate: Long = 0L,
        preOrderTime: String = "",
        preOrderNote: String = ""
    ) {
        viewModelScope.launch {
            _orderStatus.value = Resource.Loading
            val cartItem = CartItem(
                productId = product.productId,
                shopId = product.shopId,
                productName = product.productName,
                productImage = product.productImage,
                price = product.price,
                quantity = quantity
            )
            val order = Order(
                shopId = shop.shopId,
                shopName = shop.shopName,
                items = listOf(cartItem),
                totalPrice = product.price * quantity,
                isPreOrder = isPreOrder,
                preOrderDate = preOrderDate,
                preOrderTime = preOrderTime,
                preOrderNote = preOrderNote
            )
            _orderStatus.value = placeOrderUseCase(order)
        }
    }

    fun addToCart(product: Product, quantity: Int) {
        viewModelScope.launch {
            _cartStatus.value = Resource.Loading
            _cartStatus.value = addToCartUseCase(product, quantity)
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            _deleteStatus.value = Resource.Loading
            _deleteStatus.value = deleteProductUseCase(product)
        }
    }
}
