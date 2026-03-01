package com.livein.tenant.home.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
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
    data class Success(val subscriptions: List<UserSubscription>) : SubscriptionUiState()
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



    /* ---------------- SUBSCRIPTION ---------------- */

    fun loadSubscription(userId: String) {
        viewModelScope.launch {
            Log.d(TAG, "loadSubscription: Starting for userId=$userId")
            _subscriptionState.value = SubscriptionUiState.Loading

            val societyId = SharedPrefManager.getString("societyId", "")
            if (societyId.isEmpty()) {
                Log.e(TAG, "loadSubscription: Society ID not found")
                _subscriptionState.value =
                    SubscriptionUiState.Error("Society ID not found")
                return@launch
            }
            Log.d(TAG, "loadSubscription: societyId=$societyId")

            repository.getActiveSubscription(userId, societyId)
                .fold(
                    onSuccess = {
                        Log.d(TAG, "loadSubscription: Success - Found ${it.size} active subscriptions")
                        _subscriptionState.value =
                            SubscriptionUiState.Success(it)
                    },
                    onFailure = {
                        Log.e(TAG, "loadSubscription: Failed", it)
                        _subscriptionState.value =
                            SubscriptionUiState.Error(
                                it.message ?: "Failed to load subscriptions"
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
        Log.d(TAG, "createOrder: Starting for plan=${plan.type.name}, amount=${plan.priceInPaise}")

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            Log.e(TAG, "createOrder: User not logged in")
            _paymentState.value = PaymentUiState.Error("User not authenticated")
            return
        }

        _paymentState.value = PaymentUiState.Processing

        val data = hashMapOf(
            "amount" to plan.priceInPaise, // ALWAYS paise
            "currency" to "INR",
            "receipt" to "sub_${System.currentTimeMillis()}"
        )

        user.getIdToken(true)
            .addOnSuccessListener {
                Log.d(TAG, "createOrder: Token fetched, calling function")

                functions
                    .getHttpsCallable("createRazorpayOrderV2")
                    .call(data)
                    .addOnSuccessListener { result ->

                        val resultData = result.getData() as? Map<*, *>
                        val orderId = resultData?.get("id") as? String

                        Log.d(TAG, "createOrder: full result = $resultData")

                        if (orderId != null) {
                            Log.d(TAG, "createOrder: Success - orderId=$orderId")
                            _paymentState.value = PaymentUiState.Idle
                            onOrderCreated(orderId)
                        } else {
                            Log.e(TAG, "createOrder: orderId is null")
                            _paymentState.value =
                                PaymentUiState.Error("Failed to create order")
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "createOrder: Function call failed", e)
                        _paymentState.value =
                            PaymentUiState.Error(e.message ?: "Order creation failed")
                    }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "createOrder: Token fetch failed", e)
                _paymentState.value =
                    PaymentUiState.Error("Authentication failed. Please try again.")
            }
    }

    /**
     * STEP 2:
     * Verify payment & store subscription (backend only)
     */
    fun verifyPayment(
        payment: PaymentResult.Success,
        userId: String,
        plan: SubscriptionPlan,
        childInfo: ChildInfo,
        parentInfo: ParentInfo
    ) {
        Log.d(TAG, "verifyPayment: Starting - paymentId=${payment.paymentId}, orderId=${payment.orderId}")
        Log.d(TAG, "verifyPayment: Child=${childInfo.name}, Parent=${parentInfo.parentName}")

        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            Log.e(TAG, "verifyPayment: User not logged in")
            _paymentState.value = PaymentUiState.Error("User not authenticated")
            return
        }

        _paymentState.value = PaymentUiState.Processing

        val societyId = SharedPrefManager.getString("societyId", "")
        if (societyId.isEmpty()) {
            Log.e(TAG, "verifyPayment: Society ID not found")
            _paymentState.value =
                PaymentUiState.Error("Society ID not found")
            return
        }

        Log.d(TAG, "verifyPayment: societyId=$societyId")
        Log.d(TAG, "verifyPayment: Auth UID=${user.uid}")

        val startDate = repository.nowIso()
        val endDate = repository.calculateEndDate(startDate, plan.durationDays)

        val totalAmount = plan.priceInPaise

        val subscriptionData = hashMapOf(
            "userId" to userId,
            "societyId" to societyId,
            "plan" to plan.type.name.lowercase(),
            "startDate" to startDate,
            "endDate" to endDate,
            "amount" to totalAmount,
            "currency" to "INR",
            "childInfo" to hashMapOf(
                "name" to childInfo.name,
                "age" to childInfo.age,
                "schoolTiming" to childInfo.schoolTiming,
                "address" to childInfo.address
            ),
            "parentInfo" to hashMapOf(
                "parentName" to parentInfo.parentName,
                "phoneNumber" to parentInfo.phoneNumber
            )
        )

        val payload = hashMapOf(
            "razorpay_order_id" to payment.orderId,
            "razorpay_payment_id" to payment.paymentId,
            "razorpay_signature" to payment.signature,
            "subscriptionData" to subscriptionData
        )

        user.getIdToken(true)
            .addOnSuccessListener {
                Log.d(TAG, "verifyPayment: Token fetched, calling function")

                functions
                    .getHttpsCallable("verifyRazorpayPaymentV2")
                    .call(payload)
                    .addOnSuccessListener {
                        Log.d(TAG, "verifyPayment: Success - Subscription activated")
                        _paymentState.value =
                            PaymentUiState.Success("Subscription activated successfully")
                        loadSubscription(userId)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "verifyPayment: Function call failed", e)
                        _paymentState.value =
                            PaymentUiState.Error(e.message ?: "Payment verification failed")
                    }
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "verifyPayment: Token fetch failed", e)
                _paymentState.value =
                    PaymentUiState.Error("Authentication failed. Please try again.")
            }
    }

    companion object {
        private const val TAG = "SubscriptionViewModel"
    }
}
