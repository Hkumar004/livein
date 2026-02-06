package com.livein.tenant.home.data.repository

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.home.data.model.MenuRoot
import com.livein.tenant.home.data.model.UserSubscription
import kotlinx.coroutines.tasks.await
import java.time.Instant

class SubscriptionRepository {

    private val database = FirebaseDatabase.getInstance()
    private val menusRef = database.getReference("menus")
    private val subscriptionsRef = database.getReference("mess_subscriptions")

    suspend fun getActiveMenu(): Result<MenuRoot> = try {
        val snapshot = menusRef.get().await()

        snapshot.children
            .mapNotNull { it.getValue(MenuRoot::class.java)?.apply {
                menuId = it.key ?: ""
            }}
            .firstOrNull { it.menuInfo.isActive }
            ?.let { Result.success(it) }
            ?: Result.failure(Exception("No active menu found"))

    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun getActiveSubscription(
        userId: String,
        societyId: String
    ): Result<UserSubscription?> = try {

        val snapshot = subscriptionsRef
            .child(societyId)
            .child(userId)
            .get()
            .await()

        val subscription = snapshot.getValue(UserSubscription::class.java)
        Result.success(subscription?.takeIf { it.isCurrentlyActive() })

    } catch (e: Exception) {
        Result.failure(e)
    }

    fun nowIso(): String = java.time.Instant.now().toString()

    fun calculateEndDate(startIso: String, days: Int): String =
        java.time.Instant.parse(startIso)
            .plusSeconds(days * 24L * 60 * 60)
            .toString()
}
