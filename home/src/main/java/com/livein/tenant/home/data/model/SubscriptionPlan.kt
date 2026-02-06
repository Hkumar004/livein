package com.livein.tenant.home.data.model

enum class SubscriptionType(
    val displayName: String,
    val durationDays: Int,
    val priceInPaise: Int
) {
    ONE_DAY("1 Day", 1, 6000),
    ONE_WEEK("1 Week", 7, 42000),
    ONE_MONTH("1 Month", 30, 180000),
    CUSTOM("Custom Days", 0, 0),
    TEST("Test Plan", 1, 100)
}

data class SubscriptionPlan(
    val type: SubscriptionType,
    val name: String = type.displayName,
    val durationDays: Int = type.durationDays,
    val priceInPaise: Int = type.priceInPaise,
    val description: String =
        "Access to mess menu for ${type.displayName.lowercase()}"
) {
    companion object {
        const val PRICE_PER_DAY = 6000

        fun createCustomPlan(days: Int): SubscriptionPlan {
            return SubscriptionPlan(
                type = SubscriptionType.CUSTOM,
                name = "$days Days",
                durationDays = days,
                priceInPaise = PRICE_PER_DAY * days,
                description = "Access to mess menu for $days days"
            )
        }
    }
}

data class UserSubscription(
    val userId: String = "",
    val societyId: String = "",
    val plan: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val razorpay_payment_id: String = "",
    val razorpay_order_id: String = "",
    val amount: Int = 0, // paise
    val numberOfChildren: Int = 1,
    val currency: String = "INR",
    val status: String = "active"
) {
    fun isCurrentlyActive(): Boolean = try {
        status == "active" &&
                System.currentTimeMillis() <
                java.time.Instant.parse(endDate).toEpochMilli()
    } catch (e: Exception) {
        false
    }
}

sealed class PaymentResult {
    data class Success(
        val paymentId: String,
        val orderId: String,
        val signature: String
    ) : PaymentResult()

    data class Failure(val code: Int, val description: String) : PaymentResult()
    object Cancelled : PaymentResult()
}
