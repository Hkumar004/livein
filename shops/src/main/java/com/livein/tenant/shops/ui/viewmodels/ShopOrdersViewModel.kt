package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetOrdersForShopUseCase
import com.livein.tenant.shops.domain.usecase.UpdateOrderStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ShopOrdersViewModel(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getOrdersForShopUseCase = GetOrdersForShopUseCase(repository)
    private val updateOrderStatusUseCase = UpdateOrderStatusUseCase(repository)
    
    // Get shopId from navigation arguments
    private val shopId: String = savedStateHandle.get<String>("shopId")
        ?: throw IllegalStateException("shopId argument is required")

    private val _orders = MutableStateFlow<Resource<List<Order>>>(Resource.Loading)
    val orders: StateFlow<Resource<List<Order>>> = _orders

    init {
        fetchOrdersForShop()
    }

    private fun fetchOrdersForShop() {
        viewModelScope.launch {
            getOrdersForShopUseCase(shopId).collectLatest { ordersResource ->
                _orders.value = ordersResource
            }
        }
    }

    fun updateOrderStatus(order: Order, newStatus: String) {
        viewModelScope.launch {
            val result = updateOrderStatusUseCase(order, newStatus)
            // Status update will automatically trigger the flow observer
        }
    }
}
