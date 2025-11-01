package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetOrdersForCustomerUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class CustomerOrdersViewModel : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getOrdersForCustomerUseCase = GetOrdersForCustomerUseCase(repository)
    private val auth = FirebaseAuth.getInstance()

    private val _orders = MutableStateFlow<Resource<List<Order>>>(Resource.Loading)
    val orders: StateFlow<Resource<List<Order>>> = _orders

    init {
        fetchOrdersForCurrentUser()
    }

    private fun fetchOrdersForCurrentUser() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            viewModelScope.launch {
                getOrdersForCustomerUseCase(currentUser.uid).collectLatest { ordersResource ->
                    _orders.value = ordersResource
                }
            }
        } else {
            _orders.value = Resource.Error("User not logged in")
        }
    }
}


