package com.livein.tenant.delivery_partner.utils

import android.view.MenuItem
import androidx.navigation.NavController
import androidx.navigation.ui.NavigationUI

object NavigationUIFix {
    fun onNavDestinationSelected(item: MenuItem, navController: NavController): Boolean {
        return NavigationUI.onNavDestinationSelected(item, navController)
    }
}
