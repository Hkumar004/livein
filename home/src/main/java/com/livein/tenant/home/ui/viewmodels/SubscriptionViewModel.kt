package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.livein.tenant.home.data.model.*
import com.livein.tenant.home.data.repository.SubscriptionRepository
import com.livein.tenant.core.utils.SharedPrefManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class SubscriptionUiState {
    object Loading : SubscriptionUiState()
    data class Success(val subscription: UserSubscription?) : SubscriptionUiState()
    data class Error(val message: String) : SubscriptionUiState()
}

sealed class PaymentUiState {
    object Idle : PaymentUiState()
    object Processing : PaymentUiState()
    data class Success(val message: String) : PaymentUiState()
    data class Error(val message: String) : PaymentUiState()
}

sealed class MenuUiState {
    object Loading : MenuUiState()
    data class Success(val menu: MenuRoot) : MenuUiState()
    data class Error(val message: String) : MenuUiState()
}

class SubscriptionViewModel : ViewModel() {

    private val repository = SubscriptionRepository()
    private val functions = FirebaseFunctions.getInstance("us-central1")

    private val _subscriptionState =
        MutableStateFlow<SubscriptionUiState>(SubscriptionUiState.Loading)
    val subscriptionState: StateFlow<SubscriptionUiState> =
        _subscriptionState.asStateFlow()

    private val _paymentState =
        MutableStateFlow<PaymentUiState>(PaymentUiState.Idle)
    val paymentState: StateFlow<PaymentUiState> =
        _paymentState.asStateFlow()

    private val _menuState =
        MutableStateFlow<MenuUiState>(MenuUiState.Loading)
    val menuState: StateFlow<MenuUiState> =
        _menuState.asStateFlow()

    private val _childCount = MutableStateFlow(1)
    val childCount: StateFlow<Int> = _childCount.asStateFlow()

    fun incrementChildCount() {
        _childCount.value += 1
    }

    fun decrementChildCount() {
        if (_childCount.value > 1) {
            _childCount.value -= 1
        }
    }

    /* ---------------- SUBSCRIPTION ---------------- */

    fun loadSubscription(userId: String) {
        viewModelScope.launch {
            _subscriptionState.value = SubscriptionUiState.Loading

            val societyId = SharedPrefManager.getString("societyId", "")
            if (societyId.isEmpty()) {
                _subscriptionState.value =
                    SubscriptionUiState.Error("Society ID not found")
                return@launch
            }

            repository.getActiveSubscription(userId, societyId)
                .fold(
                    onSuccess = {
                        _subscriptionState.value =
                            SubscriptionUiState.Success(it)
                    },
                    onFailure = {
                        _subscriptionState.value =
                            SubscriptionUiState.Error(
                                it.message ?: "Failed to load subscription"
                            )
                    }
                )
        }
    }

    /* ---------------- MENU ---------------- */

    fun fetchMenuData() {
        viewModelScope.launch {
            _menuState.value = MenuUiState.Loading

            repository.getActiveMenu()
                .fold(
                    onSuccess = {
                        _menuState.value = MenuUiState.Success(it)
                    },
                    onFailure = {
                        _menuState.value =
                            MenuUiState.Error(
                                it.message ?: "Failed to load menu"
                            )
                    }
                )
        }
    }

    /**
     * STEP 1:
     * Create Razorpay order from backend
     */
    fun createOrder(
        userId: String,
        plan: SubscriptionPlan,
        onOrderCreated: (String) -> Unit
    ) {
        _paymentState.value = PaymentUiState.Processing

        val currentChildCount = _childCount.value
        val totalAmount = plan.priceInPaise * currentChildCount

        val data = hashMapOf(
            "amount" to totalAmount, // ALWAYS paise
            "currency" to "INR",
            "receipt" to "sub_${System.currentTimeMillis()}"
        )

        functions
            .getHttpsCallable("createRazorpayOrderV2")
            .call(data)
            .addOnSuccessListener { result ->
                val orderId =
                    (result.getData() as? Map<*, *>)?.get("id") as? String

                if (orderId != null) {
                    _paymentState.value = PaymentUiState.Idle
                    onOrderCreated(orderId)
                } else {
                    _paymentState.value =
                        PaymentUiState.Error("Failed to create order")
                }
            }
            .addOnFailureListener { e ->
                Log.e("SubscriptionViewModel", "Order creation error", e)
                _paymentState.value =
                    PaymentUiState.Error(e.message ?: "Order creation failed")
            }
    }

    /**
     * STEP 2:
     * Verify payment & store subscription (backend only)
     */
    fun verifyPayment(
        payment: PaymentResult.Success,
        userId: String,
        plan: SubscriptionPlan
    ) {
        _paymentState.value = PaymentUiState.Processing

        val societyId = SharedPrefManager.getString("societyId", "")
        if (societyId.isEmpty()) {
            _paymentState.value =
                PaymentUiState.Error("Society ID not found")
            return
        }

        val startDate = repository.nowIso()
        val endDate =
            repository.calculateEndDate(startDate, plan.durationDays)

        val currentChildCount = _childCount.value
        val totalAmount = plan.priceInPaise * currentChildCount

        val subscriptionData = hashMapOf(
            "userId" to userId,
            "societyId" to societyId,
            "plan" to plan.type.name.lowercase(),
            "startDate" to startDate,
            "endDate" to endDate,
            "amount" to totalAmount, // paise
            "numberOfChildren" to currentChildCount,
            "currency" to "INR"
        )

        val payload = hashMapOf(
            "razorpay_order_id" to payment.orderId,
            "razorpay_payment_id" to payment.paymentId,
            "razorpay_signature" to payment.signature,
            "subscriptionData" to subscriptionData
        )

        functions
            .getHttpsCallable("verifyRazorpayPaymentV2")
            .call(payload)
            .addOnSuccessListener {
                _paymentState.value =
                    PaymentUiState.Success("Subscription activated successfully")
                loadSubscription(userId)
            }
            .addOnFailureListener { e ->
                Log.e("SubscriptionViewModel", "Payment verification error", e)
                _paymentState.value =
                    PaymentUiState.Error(e.message ?: "Payment verification failed")
            }
    }
}
