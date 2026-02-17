package com.livein.tenant.delivery_partner.repository

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.delivery_partner.model.MenuRoot
import kotlinx.coroutines.tasks.await

class MenuRepository {
    private val database: DatabaseReference = FirebaseDatabase.getInstance().getReference("menus")

    suspend fun getActiveMenu(): Result<MenuRoot> {
        return try {
            val snapshot = database.get().await()

            if (snapshot.exists()) {
                for (child in snapshot.children) {
                    val menu = child.getValue(MenuRoot::class.java)
                    if (menu != null && menu.menuInfo.isActive) {
                        menu.menuId = child.key ?: ""
                        return Result.success(menu)
                    }
                }
                Result.failure(Exception("No active menu found"))
            } else {
                Result.failure(Exception("No menus found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
