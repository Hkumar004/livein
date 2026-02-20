package com.livein.tenant.homemaker

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.navigation.NavigationView
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.homemaker.databinding.ActivityHomemakerBinding

class HomemakerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomemakerBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomemakerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Setup Toolbar
        setSupportActionBar(binding.toolbar)

        // Setup navigation
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment_homemaker) as NavHostFragment
        navController = navHostFragment.navController

        // Top-level destinations (no back button, shows hamburger/tabs)
        appBarConfiguration = AppBarConfiguration(
            setOf(R.id.todaysTasksFragment, R.id.menuFragment),
            binding.drawerLayout
        )

        // Sync Toolbar with NavController
        setupActionBarWithNavController(navController, appBarConfiguration)

        // Setup Bottom Navigation
        binding.bottomNavView.setupWithNavController(navController)

        // Setup Side Navigation Drawer
        binding.navView.setupWithNavController(navController)

        // Update Top Bar branding and handle drawer icon
        val userName = SharedPrefManager.getString(SharedPrefManager.KEY_USER_NAME)
        val firstName = userName.split(" ").firstOrNull() ?: userName

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id == R.id.todaysTasksFragment || destination.id == R.id.menuFragment) {
                supportActionBar?.apply {
                    title = getString(R.string.welcome_homemaker, firstName)
                    subtitle = getString(R.string.role_homemaker)
                }
            }
        }

        // Setup Drawer header and listeners
        setupDrawer(firstName)
    }

    private fun setupDrawer(firstName: String) {
        // Update Drawer Header
        val headerView = binding.navView.getHeaderView(0)
        headerView.findViewById<TextView>(R.id.nav_header_name).text = getString(R.string.welcome_homemaker, firstName)

        // Handle custom menu items (like Logout)
        binding.navView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_logout -> {
                    logout()
                    true
                }
                else -> {
                    // Let Navigation UI handle fragment transitions
                    val handled = com.livein.tenant.homemaker.utils.NavigationUIFix.onNavDestinationSelected(menuItem, navController)
                    if (handled) {
                        binding.drawerLayout.closeDrawers()
                    }
                    handled
                }
            }
        }
    }

    private fun logout() {
        SharedPrefManager.clear()
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
        try {
            val intent = android.content.Intent(
                this,
                Class.forName("com.livein.tenant.ui.main.MainActivity")
            )
            intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        } catch (e: ClassNotFoundException) {
            e.printStackTrace()
            finishAffinity()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        return navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()
    }
}
