package com.livein.tenant.homemaker.utils

import android.view.MenuItem
import androidx.navigation.NavController
import androidx.navigation.ui.NavigationUI

object NavigationUIFix {
    /**
     * Standard onNavDestinationSelected usually works, but this allows us to
     * handle it consistently and ensures we can return true/false for manual handling.
     */
    fun onNavDestinationSelected(item: MenuItem, navController: NavController): Boolean {
        return NavigationUI.onNavDestinationSelected(item, navController)
    }
}
