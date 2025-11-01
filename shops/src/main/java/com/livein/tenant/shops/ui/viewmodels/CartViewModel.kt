package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetCartUseCase
import com.livein.tenant.shops.domain.usecase.UpdateCartItemQuantityUseCase
import com.livein.tenant.shops.domain.usecase.RemoveFromCartUseCase
import com.livein.tenant.shops.domain.usecase.PlaceOrderFromCartUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class CartViewModel : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getCartUseCase = GetCartUseCase(repository)
    private val updateCartItemQuantityUseCase = UpdateCartItemQuantityUseCase(repository)
    private val removeFromCartUseCase = RemoveFromCartUseCase(repository)
    private val placeOrderFromCartUseCase = PlaceOrderFromCartUseCase(repository)

    private val _cartItems = MutableStateFlow<Resource<List<CartItem>>>(Resource.Loading)
    val cartItems: StateFlow<Resource<List<CartItem>>> = _cartItems

    private val _placeOrderStatus = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val placeOrderStatus: StateFlow<Resource<Unit>> = _placeOrderStatus

    init {
        fetchCart()
    }

    private fun fetchCart() {
        viewModelScope.launch {
            getCartUseCase().collectLatest { resource ->
                _cartItems.value = resource
            }
        }
    }

    fun increaseQuantity(item: CartItem) {
        viewModelScope.launch {
            val newQuantity = item.quantity + 1
            updateCartItemQuantityUseCase(item.productId, newQuantity)
        }
    }

    fun decreaseQuantity(item: CartItem) {
        viewModelScope.launch {
            if (item.quantity > 1) {
                val newQuantity = item.quantity - 1
                updateCartItemQuantityUseCase(item.productId, newQuantity)
            } else {
                // If quantity is 1, remove the item instead
                removeItem(item)
            }
        }
    }

    fun removeItem(item: CartItem) {
        viewModelScope.launch {
            removeFromCartUseCase(item.productId)
        }
    }

    fun placeOrderFromCart(
        isPreOrder: Boolean = false,
        preOrderDate: Long = 0L,
        preOrderTime: String = "",
        preOrderNote: String = ""
    ) {
        viewModelScope.launch {
            _placeOrderStatus.value = Resource.Loading
            
            // Get the first shopId from cart items
            val currentCart = _cartItems.value
            if (currentCart is Resource.Success && currentCart.data.isNotEmpty()) {
                val shopId = currentCart.data.first().shopId
                _placeOrderStatus.value = placeOrderFromCartUseCase(
                    shopId, isPreOrder, preOrderDate, preOrderTime, preOrderNote
                )
            } else {
                _placeOrderStatus.value = Resource.Error("Cart is empty")
            }
        }
    }

    fun resetPlaceOrderStatus() {
        _placeOrderStatus.value = Resource.Success(Unit)
    }
}

