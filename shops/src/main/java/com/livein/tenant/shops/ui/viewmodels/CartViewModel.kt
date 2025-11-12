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
import com.livein.tenant.shops.domain.usecase.ClearCartUseCase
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
    private val clearCartUseCase = ClearCartUseCase(repository)

    private val _cartItems = MutableStateFlow<Resource<List<CartItem>>>(Resource.Loading)
    val cartItems: StateFlow<Resource<List<CartItem>>> = _cartItems

    private val _placeOrderStatus = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val placeOrderStatus: StateFlow<Resource<Unit>> = _placeOrderStatus
    
    private var hasPlacedOrder = false // Track if an order was actually placed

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
            hasPlacedOrder = false // Reset flag
            
            // Get current cart items
            val currentCart = _cartItems.value
            if (currentCart !is Resource.Success || currentCart.data.isEmpty()) {
                _placeOrderStatus.value = Resource.Error("Cart is empty")
                return@launch
            }
            
            val cartItems = currentCart.data
            
            // Group cart items by shopId
            val itemsByShop = cartItems.groupBy { it.shopId }
            val shopIds = itemsByShop.keys.toList()
            
            // If single product or all from same shop, place one order
            if (shopIds.size == 1) {
                val shopId = shopIds.first()
                val result = placeOrderFromCartUseCase(
                    shopId, isPreOrder, preOrderDate, preOrderTime, preOrderNote
                )
                hasPlacedOrder = result is Resource.Success
                
                // After successful order, explicitly clear entire cart to ensure it's empty
                if (result is Resource.Success) {
                    clearCartUseCase()
                }
                
                _placeOrderStatus.value = result
            } else {
                // Multiple shops - place orders sequentially
                var successCount = 0
                var errorCount = 0
                val errors = mutableListOf<String>()
                
                for (shopId in shopIds) {
                    val result = placeOrderFromCartUseCase(
                        shopId, isPreOrder, preOrderDate, preOrderTime, preOrderNote
                    )
                    when (result) {
                        is Resource.Success -> {
                            successCount++
                            hasPlacedOrder = true
                        }
                        is Resource.Error -> {
                            errorCount++
                            errors.add("Shop order failed: ${result.message}")
                        }
                        is Resource.Loading -> {
                            // Should not happen, but handle it
                        }
                    }
                }
                
                // Report overall result
                when {
                    successCount == shopIds.size -> {
                        // All orders placed successfully - explicitly clear entire cart
                        // This ensures cart is empty even if individual removals had timing issues
                        clearCartUseCase()
                        _placeOrderStatus.value = Resource.Success(Unit)
                    }
                    successCount > 0 -> {
                        // Partial success - items from successful orders should be removed
                        // Cart will auto-update via real-time listener
                        _placeOrderStatus.value = Resource.Error(
                            "$successCount order(s) placed successfully. $errorCount order(s) failed: ${errors.joinToString("; ")}"
                        )
                    }
                    else -> {
                        _placeOrderStatus.value = Resource.Error(
                            "All orders failed: ${errors.joinToString("; ")}"
                        )
                    }
                }
            }
        }
    }
    
    fun hasOrderBeenPlaced(): Boolean = hasPlacedOrder

    fun resetPlaceOrderStatus() {
        _placeOrderStatus.value = Resource.Success(Unit)
        hasPlacedOrder = false
    }
}

