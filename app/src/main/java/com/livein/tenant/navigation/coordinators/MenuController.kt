package com.livein.tenant.navigation.coordinators

import android.view.MenuItem
import android.widget.Toast
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.R
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.databinding.ActivityMainBinding
import com.livein.tenant.ui.main.MainActivity

/**
 * MenuController encapsulates bottom navigation item selection logic.
 *
 * IMPORTANT:
 * - No behavior change from the previous inline logic in MainActivity.
 * - All navigation destinations and guards remain identical.
 */
object MenuController {

    fun handleSelection(
            activity: MainActivity,
            item: MenuItem,
            binding: ActivityMainBinding,
            navController: NavController,
            navOptions: NavOptions,
            navOptionsClearBackStack: NavOptions
    ): Boolean {
        // Handle "My Shop Orders" for shop owners - this is a custom menu item not in nav graph
        if (item.itemId == R.id.shopOrdersMenuItem) {
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser != null) {
                FirebaseDatabase.getInstance()
                        .getReference("shops")
                        .orderByChild("ownerUserId")
                        .equalTo(currentUser.uid)
                        .limitToFirst(1)
                        .get()
                        .addOnSuccessListener { snapshot ->
                            val shopSnapshot = snapshot.children.firstOrNull()
                            if (shopSnapshot != null) {
                                val shopId = shopSnapshot.key ?: ""
                                if (shopId.isNotEmpty()) {
                                    val bundle =
                                            android.os.Bundle().apply {
                                                putString("shopId", shopId)
                                            }
                                    try {
                                        navController.navigate(
                                                R.id.action_global_shopOrdersFragment,
                                                bundle,
                                                navOptions
                                        )
                                    } catch (e: Exception) {
                                        e.printStackTrace()
                                        Toast.makeText(
                                                        activity,
                                                        "Navigation error: ${e.message}",
                                                        Toast.LENGTH_SHORT
                                                )
                                                .show()
                                    }
                                } else {
                                    Toast.makeText(activity, "Shop not found", Toast.LENGTH_SHORT)
                                            .show()
                                }
                            } else {
                                Toast.makeText(
                                                activity,
                                                "No shop found. Please create a shop first.",
                                                Toast.LENGTH_SHORT
                                        )
                                        .show()
                            }
                        }
                        .addOnFailureListener { e ->
                            e.printStackTrace()
                            Toast.makeText(
                                            activity,
                                            "Error loading shop: ${e.message}",
                                            Toast.LENGTH_SHORT
                                    )
                                    .show()
                        }
            } else {
                Toast.makeText(activity, "Please log in first", Toast.LENGTH_SHORT).show()
            }
            return true
        }

        if (item.itemId == R.id.socialFeedFragment) {
            navController.navigate(R.id.action_global_socialFeedFragment, null, navOptions)
        }

        // Check if user is trying to navigate to LocalShops (Society Shops)
        if (item.itemId == R.id.localShopsFragment) {
            val currentUser = FirebaseAuth.getInstance().currentUser
            val isUserVerified = SharedPrefManager.isUserVerified()

            return if (currentUser == null || !isUserVerified) {
                navController.navigate(
                        R.id.action_global_accountApprovalFragment,
                        null,
                        navOptionsClearBackStack
                )
                false
            } else {
                navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                true
            }
        }

        // City Shops
        if (item.itemId == R.id.cityShopsFragment) {
            navController.navigate(R.id.action_global_cityShopsFragment, null, navOptions)
            return true
        }

        // Customer Orders
        if (item.itemId == R.id.customerOrdersFragment) {
            navController.navigate(R.id.action_global_customerOrdersFragment, null, navOptions)
            return true
        }

        // Default handling
        return try {
            navController.navigate(item.itemId, null, navOptions)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
