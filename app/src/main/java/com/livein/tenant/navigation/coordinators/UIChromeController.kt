package com.livein.tenant.navigation.coordinators

import android.view.View
import androidx.drawerlayout.widget.DrawerLayout
import com.livein.tenant.databinding.ActivityMainBinding

/**
 * UIChromeController handles UI visibility for app bar, bottom navigation,
 * drawer lock state, and loading container. Pure UI state; no navigation.
 *
 * Behavior is identical to the previous inline MainActivity logic.
 */
object UIChromeController {

    data class DestinationVisibility(
        val showAppBarAndBottomNav: Boolean,
        val showCardExpand: Boolean,
        val lockDrawer: Boolean
    )

    fun applyDestinationVisibility(
        binding: ActivityMainBinding,
        visibility: DestinationVisibility
    ) {
        if (visibility.showAppBarAndBottomNav) {
            binding.cardView.visibility = View.VISIBLE
            binding.bottomNavigationView.visibility = View.VISIBLE
            binding.cardExpandMoredetails.visibility = View.GONE
            binding.drawerLayoutMain.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
        } else {
            binding.cardView.visibility = View.GONE
            binding.bottomNavigationView.visibility = View.GONE
            binding.cardExpandMoredetails.visibility = if (visibility.showCardExpand) View.VISIBLE else View.GONE
            binding.drawerLayoutMain.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        }
        if (!visibility.showAppBarAndBottomNav) {
            // When hiding chrome, ensure loading is not unintentionally shown/hidden here
            binding.loadingContainer.visibility = binding.loadingContainer.visibility
        }

    }

    fun showMainUI(binding: ActivityMainBinding) {
        binding.loadingContainer.visibility = View.GONE
        binding.cardView.visibility = View.VISIBLE
        binding.bottomNavigationView.visibility = View.VISIBLE
        // Note: fabMessSubscription visibility will be handled by onDestinationChangedListener
    }
}


