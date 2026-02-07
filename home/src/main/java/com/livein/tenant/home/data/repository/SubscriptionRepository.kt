package com.livein.tenant.home.data.repository

import android.util.Log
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
        Log.d(TAG, "getActiveMenu: Fetching active menu from Firebase")
        val snapshot = menusRef.get().await()

        snapshot.children
            .mapNotNull { it.getValue(MenuRoot::class.java)?.apply {
                menuId = it.key ?: ""
            }}
            .firstOrNull { it.menuInfo.isActive }
            ?.let { 
                Log.d(TAG, "getActiveMenu: Found active menu - ${it.menuId}")
                Result.success(it) 
            }
            ?: run {
                Log.w(TAG, "getActiveMenu: No active menu found")
                Result.failure(Exception("No active menu found"))
            }

    } catch (e: Exception) {
        Log.e(TAG, "getActiveMenu: Exception occurred", e)
        Result.failure(e)
    }

    suspend fun getActiveSubscription(
        userId: String,
        societyId: String
    ): Result<List<UserSubscription>> = try {
        Log.d(TAG, "getActiveSubscription: Fetching for userId=$userId, societyId=$societyId")

        val snapshot = subscriptionsRef
            .child(societyId)
            .child(userId)
            .get()
            .await()

        val subscriptions = snapshot.children.mapNotNull { child ->
            try {
                child.getValue(UserSubscription::class.java)?.copy(id = child.key ?: "")
            } catch (e: Exception) {
                Log.w(TAG, "getActiveSubscription: Skipping malformed child ${child.key}", e)
                null
            }
        }
        .filter { it.isCurrentlyActive() }

        Log.d(TAG, "getActiveSubscription: Found ${snapshot.childrenCount} total, ${subscriptions.size} active")
        Result.success(subscriptions)

    } catch (e: Exception) {
        Log.e(TAG, "getActiveSubscription: Exception occurred", e)
        Result.failure(e)
    }

    fun nowIso(): String = java.time.Instant.now().toString()

    fun calculateEndDate(startIso: String, days: Int): String =
        java.time.Instant.parse(startIso)
            .plusSeconds(days * 24L * 60 * 60)
            .toString()

    companion object {
        private const val TAG = "SubscriptionRepository"
    }
}
