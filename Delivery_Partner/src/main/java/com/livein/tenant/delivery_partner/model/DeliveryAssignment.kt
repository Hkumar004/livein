package com.livein.tenant.delivery_partner.model

import com.google.firebase.database.IgnoreExtraProperties

@IgnoreExtraProperties
data class DeliveryAssignment(
    val id: String = "",
    val childName: String = "",
    val societyId: String = "",
    val subscriptionId: String = "",
    val date: String = "",
    val status: String = "pending",
    val cancellationReason: String? = null
)
