package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ShopOrderDetailsViewModel(
    private val shopId: String,
    private val orderId: String
) : ViewModel() {

    private val repository = ShopRepositoryImpl()
    private val ordersRef = FirebaseDatabase.getInstance().getReference("orders").child(shopId)
    private var listener: ValueEventListener? = null

    private val _order = MutableStateFlow<Resource<Order>>(Resource.Loading)
    val order: StateFlow<Resource<Order>> = _order

    // Initialize as Loading to avoid showing success toast on fragment load
    private val _updateStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val updateStatus: StateFlow<Resource<Unit>> = _updateStatus
    
    var hasInitiatedUpdate = false // Track if an update was actually initiated
        private set

    init {
        fetchOrderDetails()
    }

    private fun fetchOrderDetails() {
        viewModelScope.launch {
            _order.value = Resource.Loading
            val query = ordersRef.child(orderId)
            listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (snapshot.exists()) {
                        try {
                            val orderData = snapshot.getValue(Order::class.java)
                            if (orderData != null) {
                                // Handle preOrder field
                                val preOrderValue = snapshot.child("preOrder").getValue(Boolean::class.java)
                                    ?: snapshot.child("isPreOrder").getValue(Boolean::class.java)
                                    ?: false
                                
                                val orderIdFromKey = snapshot.key ?: ""
                                val orderWithId = if (orderData.orderId.isEmpty()) {
                                    orderData.copy(orderId = orderIdFromKey)
                                } else {
                                    orderData
                                }
                                orderWithId.isPreOrder = preOrderValue
                                
                                _order.value = Resource.Success(orderWithId)
                            } else {
                                _order.value = Resource.Error("Failed to parse order data")
                            }
                        } catch (e: Exception) {
                            _order.value = Resource.Error("Error loading order: ${e.message}")
                        }
                    } else {
                        _order.value = Resource.Error("Order not found")
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    _order.value = Resource.Error(error.message)
                }
            }
            listener?.let { query.addValueEventListener(it) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        listener?.let {
            ordersRef.child(orderId).removeEventListener(it)
        }
    }

    fun updateOrderStatus(order: Order, newStatus: String) {
        viewModelScope.launch {
            hasInitiatedUpdate = true // Mark that an update was initiated
            _updateStatus.value = Resource.Loading
            val result = repository.updateOrderStatus(order, newStatus)
            _updateStatus.value = result
        }
    }
}

