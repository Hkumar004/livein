package com.livein.tenant.homemaker.repository

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.homemaker.model.MenuRoot
import kotlinx.coroutines.tasks.await

class MenuRepository {
    private val database: DatabaseReference = FirebaseDatabase.getInstance().getReference("menus")
    suspend fun getActiveMenu(): Result<MenuRoot> {
        return try {
            val snapshot = database
                .get()
                .addOnSuccessListener {
                    it.ref.keepSynced(false)
                }
                .await()

            if (snapshot.exists()) {
                val menuChildren = snapshot.children.toList()
                for (child in menuChildren) {
                    val menu = child.getValue(MenuRoot::class.java)
                    android.util.Log.d(
                        "MenuRepository",
                        "Checking menu: ${child.key}, isActive: ${menu?.menuInfo?.isActive}"
                    )

                    if (menu != null && menu.menuInfo.isActive) {
                        menu.menuId = child.key ?: ""
                        return Result.success(menu)
                    }
                }

                val keys = snapshot.children.mapNotNull { it.key }.joinToString(", ")
                Result.failure(Exception("No active menu found among ${menuChildren.size} items. Keys: $keys"))
            } else {
                Result.failure(Exception("No menus found at path: ${database.path}"))
            }
        } catch (e: Exception) {
            android.util.Log.e("MenuRepository", "Error fetching menu", e)
            Result.failure(e)
        }
    }
}
