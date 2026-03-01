package com.livein.tenant.home.payment

import android.app.Activity
import com.livein.tenant.home.data.model.PaymentResult
import com.livein.tenant.home.data.model.SubscriptionPlan
import com.razorpay.Checkout
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import org.json.JSONObject

class RazorpayManager(
        private val activity: Activity,
        private val onPaymentResult: (PaymentResult) -> Unit
) : PaymentResultWithDataListener {

    companion object {
        private const val KEY_ID = "rzp_live_rqQ9CJZRxykfqC"
        private const val COMPANY_NAME = "Livein Mess"
        private const val CURRENCY = "INR"
    }

    init {
        Checkout.preload(activity.applicationContext)
        attachListener()
    }

    fun attachListener() {
        if (activity is RazorpayCallbackHost) {
            activity.setPaymentResultListener(this)
        }
    }

    fun cleanup() {
        if (activity is RazorpayCallbackHost) {
            activity.removePaymentResultListener()
        }
    }

    fun initiatePayment(plan: SubscriptionPlan, orderId: String, email: String, phone: String) {
        val checkout = Checkout()
        checkout.setKeyID(KEY_ID)
        val formattedPhone = if (phone.startsWith("+91")) phone else "+91$phone"

        val options =
                JSONObject().apply {
                    put("name", COMPANY_NAME)
                    put("description", plan.description)
                    put("currency", CURRENCY)
                    put("amount", plan.priceInPaise)
                    put("order_id", orderId)
                    put(
                            "prefill",
                            JSONObject().apply {
                                put("email", email)
                                put("contact", formattedPhone)
                            }
                    )
                }

        try {
            checkout.open(activity, options)
        } catch (e: Exception) {
            onPaymentResult(PaymentResult.Failure(-1, e.message ?: "Razorpay launch failed"))
        }
    }

    override fun onPaymentSuccess(id: String?, data: PaymentData?) {
        if (id != null && data != null) {
            onPaymentResult(PaymentResult.Success(id, data.orderId ?: "", data.signature ?: ""))
        } else {
            onPaymentResult(PaymentResult.Failure(-1, "Invalid payment data"))
        }
    }

    override fun onPaymentError(code: Int, msg: String?, data: PaymentData?) {
        onPaymentResult(PaymentResult.Failure(code, msg ?: "Payment failed"))
    }
}
