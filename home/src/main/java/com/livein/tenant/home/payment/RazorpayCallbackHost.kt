package com.livein.tenant.home.payment

import com.razorpay.PaymentResultWithDataListener

interface RazorpayCallbackHost {
    fun setPaymentResultListener(listener: PaymentResultWithDataListener?)
    fun removePaymentResultListener()
}
