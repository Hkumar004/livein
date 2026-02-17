package com.livein.tenant.delivery_partner

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import androidx.navigation.ui.setupWithNavController
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.delivery_partner.databinding.ActivityDeliveryPartnerBinding

class DeliveryPartnerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeliveryPartnerBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeliveryPartnerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        val navHostFragment =
                supportFragmentManager.findFragmentById(R.id.nav_host_fragment_delivery) as
                        NavHostFragment
        navController = navHostFragment.navController

        appBarConfiguration =
                AppBarConfiguration(
                        setOf(R.id.todaysDeliveriesFragment, R.id.menuFragment),
                        binding.drawerLayout
                )

        setupActionBarWithNavController(navController, appBarConfiguration)
        binding.bottomNavView.setupWithNavController(navController)
        binding.navView.setupWithNavController(navController)

        val userName = SharedPrefManager.getString(SharedPrefManager.KEY_USER_NAME)
        val firstName = userName.split(" ").firstOrNull() ?: userName

        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id == R.id.todaysDeliveriesFragment ||
                            destination.id == R.id.menuFragment
            ) {
                supportActionBar?.apply {
                    title = getString(R.string.welcome_delivery_partner, firstName)
                    subtitle = getString(R.string.role_delivery_partner)
                }
            }
        }

        setupDrawer(firstName)
    }

    private fun setupDrawer(firstName: String) {
        val headerView = binding.navView.getHeaderView(0)
        headerView.findViewById<TextView>(R.id.nav_header_name).text =
                getString(R.string.welcome_delivery_partner, firstName)

        binding.navView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_logout -> {
                    logout()
                    true
                }
                else -> {
                    val handled =
                            androidx.navigation.ui.NavigationUI.onNavDestinationSelected(
                                    menuItem,
                                    navController
                            )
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
            val intent =
                    android.content.Intent(
                            this,
                            Class.forName("com.livein.tenant.ui.main.MainActivity")
                    )
            intent.flags =
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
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
