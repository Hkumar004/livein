package com.livein.tenant.ui.main

import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.Lifecycle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.GravityCompat
import androidx.core.os.bundleOf
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.snackbar.Snackbar
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.R
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.data.session.SessionGatekeeper
import com.livein.tenant.databinding.ActivityMainBinding
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.navigation.coordinators.RoleRouter
import com.livein.tenant.chef.ChefDashboardActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity(), AppNavigator {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appUpdateManager: AppUpdateManager
    private var isExpanded = false
    private var targetHeight = 0
    private lateinit var userName: String
    private lateinit var societyName: String
    private lateinit var flatDetails: String
    private lateinit var contactNo: String
    private var menuItemsSetup = false // Flag to track if menu items have been set up
    private var currentRole: String? = null // Track current role to detect changes
    private var isDataLoading = false // Flag to prevent multiple simultaneous data loading calls
    private val notificationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val navController: NavController by lazy {
        (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController
    }

    companion object {
        private const val IMMEDIATE_UPDATE_REQUEST_CODE = 1001
    }

    private fun isDebugBuild(): Boolean {
        return (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }
    
    // NavOptions for clearing back stack
    private val navOptionsClearBackStack: NavOptions by lazy {
        NavOptions.Builder()
            .setPopUpTo(R.id.nav_graph, true)
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.fade_in)
            .setExitAnim(R.anim.fade_out)
            .setPopEnterAnim(R.anim.fragment_pop_enter)
            .setPopExitAnim(R.anim.fade_out)
            .build()
    }
    
    // NavOptions for keeping bottom navigation visible
    private val navOptions: NavOptions by lazy {
        NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.fade_in)
            .setExitAnim(R.anim.fade_out)
            .setPopEnterAnim(R.anim.fragment_pop_enter)
            .setPopExitAnim(R.anim.fade_out)
            .build()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen()
        appUpdateManager = AppUpdateManagerFactory.create(this)
        createNotificationChannel()
        requestNotificationPermission()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Enforce forced immediate in-app update before normal app usage
        // IMPORTANT: Skip this entirely in debug builds so local development is not affected.
        if (!isDebugBuild()) {
            checkForAppUpdate()
        }

        // Setup BottomNavigationView with NavController FIRST (for standard menu items)
        binding.bottomNavigationView.setupWithNavController(navController)
        
        // THEN override with custom listener to handle special cases
        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            Log.d("MainActivity", "Bottom nav item clicked: ${item.itemId}, title: ${item.title}")
            
            // Handle "My Shop Orders" for shop owners - this is a custom menu item not in nav graph
            if (item.itemId == R.id.shopOrdersMenuItem) {
                Log.d("MainActivity", "My Shop Orders clicked - handling custom navigation")
                val currentUser = FirebaseAuth.getInstance().currentUser
                if (currentUser != null) {
                    Log.d("MainActivity", "Fetching shop for user: ${currentUser.uid}")
                    // Get shop owner's shopId and navigate to shop orders
                    FirebaseDatabase.getInstance().getReference("shops")
                        .orderByChild("ownerUserId")
                        .equalTo(currentUser.uid)
                        .limitToFirst(1)
                        .get()
                        .addOnSuccessListener { snapshot ->
                            Log.d("MainActivity", "Shop query result: ${snapshot.childrenCount} shops found")
                            val shopSnapshot = snapshot.children.firstOrNull()
                            if (shopSnapshot != null) {
                                val shopId = shopSnapshot.key ?: ""
                                Log.d("MainActivity", "Navigating to shop orders with shopId: $shopId")
                                if (shopId.isNotEmpty()) {
                                    val bundle = android.os.Bundle().apply {
                                        putString("shopId", shopId)
                                    }
                                    try {
                                        // Use global action to navigate
                                        navController.navigate(R.id.action_global_shopOrdersFragment, bundle, navOptions)
                                        Log.d("MainActivity", "Navigation to shopOrdersFragment successful")
                                    } catch (e: Exception) {
                                        Log.e("MainActivity", "Navigation error: ${e.message}", e)
                                        e.printStackTrace()
                                        Toast.makeText(this@MainActivity, "Navigation error: ${e.message}", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Log.w("MainActivity", "Shop ID is empty")
                                    Toast.makeText(this@MainActivity, "Shop not found", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Log.w("MainActivity", "No shop found for user")
                                Toast.makeText(this@MainActivity, "No shop found. Please create a shop first.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .addOnFailureListener { e ->
                            Log.e("MainActivity", "Error loading shop: ${e.message}", e)
                            e.printStackTrace()
                            Toast.makeText(this@MainActivity, "Error loading shop: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    Log.w("MainActivity", "User not logged in")
                    Toast.makeText(this@MainActivity, "Please log in first", Toast.LENGTH_SHORT).show()
                }
                true // Return true to indicate we handled the click
            }
            // Prevent navigation to Home fragment for "Candeur 40" society users
            else if (item.itemId == R.id.homeFragment) {
                val societyName = SharedPrefManager.getString("societyName")
                val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)
                if (isCandeur40) {
                    Log.d("MainActivity", "Preventing Home navigation for Candeur 40")
                    false // Prevent navigation
                } else {
                    // Manually navigate to home
                    navController.navigate(R.id.action_global_homeFragment, null, navOptions)
                    true
                }
            }
            // Check if user is trying to navigate to LocalShops (Society Shops)
            else if (item.itemId == R.id.localShopsFragment) {
                val currentUser = FirebaseAuth.getInstance().currentUser
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                val isUserVerified = sharedPref.getBoolean("isUserVerified", false)
                
                if (currentUser == null || !isUserVerified) {
                    // User not authenticated or not verified - redirect to approval screen
                    navController.navigate(R.id.action_global_accountApprovalFragment, null, navOptionsClearBackStack)
                    false // Prevent default navigation
                } else {
                    // Manually navigate to local shops
                    navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                    true
                }
            }
            // Handle City Shops
            else if (item.itemId == R.id.cityShopsFragment) {
                Log.d("MainActivity", "City Shops clicked - navigating manually")
                navController.navigate(R.id.action_global_cityShopsFragment, null, navOptions)
                true
            }
            // Handle Customer Orders
            else if (item.itemId == R.id.customerOrdersFragment) {
                Log.d("MainActivity", "Customer Orders clicked - navigating manually")
                navController.navigate(R.id.action_global_customerOrdersFragment, null, navOptions)
                true
            }
            else {
                // For any other items, let setupWithNavController handle it
                // But we need to manually trigger navigation since we're overriding the listener
                Log.d("MainActivity", "Unknown item clicked: ${item.itemId}, allowing default")
                // Try to navigate using the item ID as fragment ID
                try {
                    navController.navigate(item.itemId, null, navOptions)
                    true
                } catch (e: Exception) {
                    Log.e("MainActivity", "Navigation failed for item: ${item.itemId}", e)
                    false
                }
            }
        }

        // Listen for destination changes to update UI visibility (drawer, toolbar, bottom nav, etc.)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val societyName = SharedPrefManager.getString("societyName")
            
            // CRITICAL: For new registrations navigating to LocalShops, show loading until data is ready
            // BUT: Don't trigger loading if it's already in progress to prevent infinite loops
            if (destination.id == R.id.localShopsFragment && !isDataLoading) {
                val currentUser = FirebaseAuth.getInstance().currentUser
                if (currentUser != null && societyName.isEmpty()) {
                    // Data not loaded yet - show loading and trigger data loading
                    binding.loadingContainer.visibility = View.VISIBLE
                    binding.cardView.visibility = View.GONE
                    binding.bottomNavigationView.visibility = View.GONE
                    
                    // Trigger data loading only if not already loading
                    if (!isDataLoading) {
                        isDataLoading = true
                        verifyUserStatusAndNavigate(currentUser.uid)
                        return@addOnDestinationChangedListener
                    }
                }
            }
            
            // If society name is not loaded yet, don't process navigation changes
            // The loading container should be visible and will handle navigation after data loads
            if (societyName.isEmpty() && binding.loadingContainer.visibility == View.VISIBLE) {
                return@addOnDestinationChangedListener
            }
            
            val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)
            
            // Redirect Candeur 40 users away from HomeFragment
            if (destination.id == R.id.homeFragment && isCandeur40) {
                Log.d("MainActivity", "Redirecting Candeur 40 user away from HomeFragment")
                navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                return@addOnDestinationChangedListener
            }
            
            // List destination IDs where UI should be shown.
            val baseDestinations = listOf(
                // R.id.communityFragment, // Hidden from bottom navigation
                R.id.localShopsFragment,
                R.id.cityShopsFragment,
                R.id.customerOrdersFragment,
                R.id.requestFoodFragment, // Request Food for tenants
                R.id.shopOrdersFragment, // Shop owner's orders
                R.id.shopOrderDetailsFragment, // Shop owner's order details
                // R.id.billsFragment // Hidden from bottom navigation
            )
            
            // Add homeFragment only if NOT Candeur 40
            val showToolAndNavBar = if (isCandeur40) {
                baseDestinations
            } else {
                baseDestinations + R.id.homeFragment
            }
            
            val shouldShow = destination.id in showToolAndNavBar
            if (shouldShow) {
                // CRITICAL: For new registrations, ensure data is loaded and UI is set up
                // Check if we have user data in SharedPreferences but menu items aren't set up yet
                val userName = SharedPrefManager.getString("userName")
                val flatDetails = SharedPrefManager.getString("flatDetails")
                val contactNo = SharedPrefManager.getString("contactNo")
                
                // If we have data but menu items aren't set up, set them up now
                if (!menuItemsSetup && userName.isNotEmpty() && societyName.isNotEmpty()) {
                    Log.d("MainActivity", "Setting up menu items on destination change (new registration)")
                    // Get role from Firebase to set up menu items correctly
                    val currentUser = FirebaseAuth.getInstance().currentUser
                    if (currentUser != null) {
                        // Fetch role from Firebase to set up menu items with correct visibility
                        FirebaseDatabase.getInstance().getReference("users").child(currentUser.uid)
                            .get()
                            .addOnSuccessListener { dataSnapshot ->
                                if (dataSnapshot.exists()) {
                                    val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                                    val role = roleRaw.trim().lowercase()
                                    // Set up menu items with role for immediate visibility setting
                                    setupBottomNavigationForSociety(role)
                                    Log.d("MainActivity", "Menu items set up with role: $role (from destination change)")
                                } else {
                                    // Fallback to async setup
                                    setupBottomNavigationForSociety()
                                }
                            }
                            .addOnFailureListener {
                                // Fallback to async setup on error
                                setupBottomNavigationForSociety()
                            }
                    } else {
                        setupBottomNavigationForSociety()
                    }
                } else if (!menuItemsSetup) {
                    // No data yet, but still try to set up (will use async)
                    setupBottomNavigationForSociety()
                }
                
                // Update app bar if data is available
                if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                    // Update app bar immediately
                    binding.textViewName.text = userName
                    binding.textView18.text = "$societyName $flatDetails"
                    binding.textView19.text = contactNo
                    Log.d("MainActivity", "App bar updated: $userName, $societyName $flatDetails")
                    
                    // Also use post() as a safety measure to ensure updates are applied
                    binding.cardView.post {
                        binding.textViewName.text = userName
                        binding.textView18.text = "$societyName $flatDetails"
                        binding.textView19.text = contactNo
                    }
                } else {
                    // Data not in SharedPreferences yet - try to load from Firebase
                    val currentUser = FirebaseAuth.getInstance().currentUser
                    if (currentUser != null && binding.loadingContainer.visibility == View.VISIBLE) {
                        // Load data from Firebase
                        verifyUserStatusAndNavigate(currentUser.uid)
                        return@addOnDestinationChangedListener
                    }
                }
                
                binding.cardView.visibility = View.VISIBLE
                binding.bottomNavigationView.visibility = View.VISIBLE
                binding.drawerLayoutMain.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED)
            } else {
                binding.cardView.visibility = View.GONE
                binding.bottomNavigationView.visibility = View.GONE
                binding.cardExpandMoredetails.visibility = View.GONE
                binding.drawerLayoutMain.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
            }
        }

        // Hide app bar and bottom navigation initially - will show after data loads
        binding.cardView.visibility = View.GONE
        binding.bottomNavigationView.visibility = View.GONE
        binding.cardExpandMoredetails.visibility = View.GONE
        
        // Show loading container in fragment area - hide all UI until data is loaded
        binding.loadingContainer.visibility = View.VISIBLE
        
        // Hide menu items immediately to prevent brief appearance
        hideMenuItemsUntilDataLoaded()
        
        // Load user data and handle navigation
        userName = SharedPrefManager.getString("userName")
        societyName = SharedPrefManager.getString("societyName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        contactNo = SharedPrefManager.getString("contactNo")

        if (savedInstanceState == null) {
            // Check if app was opened from a notification
            handleNotificationNavigation(intent)
            if (intent.extras?.getString("notification_screen") == null) {
                // Check if user is already logged in - verify with database, not just SharedPreferences
                val currentUser = FirebaseAuth.getInstance().currentUser
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                val isProfileCreated = sharedPref.getBoolean("isProfileCreated", false)

                val launchAction = SessionGatekeeper.decideOnLaunch(
                    currentUserUid = currentUser?.uid,
                    isProfileCreated = isProfileCreated
                )

                when (launchAction) {
                    is SessionGatekeeper.LaunchAction.VerifyUserStatus -> {
                        // Verify user status from database and load all user data
                        // This will update app bar, bottom navigation, and navigate appropriately
                        verifyUserStatusAndNavigate(launchAction.uid)
                    }

                    SessionGatekeeper.LaunchAction.ShowLogin -> {
                        // User not logged in - hide loading and navigate to login
                        binding.loadingContainer.visibility = View.GONE
                        navigateTo(Destination.LoginFragment)
                    }

                    SessionGatekeeper.LaunchAction.NoOp -> {
                        // Intentionally do nothing (currently unused branch)
                    }
                }
            } else {
                // Notification navigation - hide loading container
                binding.loadingContainer.visibility = View.GONE
            }
        } else {
            // If savedInstanceState is not null, restore UI from SharedPreferences
            if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                // Data is available - update UI and show app bar/bottom nav
                binding.textViewName.text = userName
                binding.textView18.text = "$societyName $flatDetails"
                binding.textView19.text = contactNo
                // Update bottom navigation after profile data is available
                // This will set up menu items visibility (Home, My Orders) based on role and society
                setupBottomNavigationForSociety()
                // Show app bar and bottom navigation, hide loading
                // Note: setupOrdersMenuItemVisibility is called inside setupBottomNavigationForSociety
                showMainUI()
            } else {
                // If data not in SharedPreferences, fetch from Firebase
                FirebaseAuth.getInstance().currentUser?.uid?.let { checkUserProfile(it) }
            }
        }

        binding.sideNavigationView.setNavigationItemSelectedListener { menuItem ->
            handleMenuItemClick(menuItem)
            true
        }
        binding.imgSidemenu.setOnClickListener { openDrawer() }
        binding.imageView3.setOnClickListener { navigateTo(Destination.NotificationsFragment) }
        binding.imgSearch.setOnClickListener { navigateTo(Destination.SearchResultFragment) }
        binding.textViewName.text


        binding.cardExpandMoredetails.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                binding.cardExpandMoredetails.viewTreeObserver.removeOnPreDrawListener(this)
                binding.cardExpandMoredetails.measure(
                    View.MeasureSpec.makeMeasureSpec(binding.cardExpandMoredetails.width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                targetHeight = 200
                binding.cardExpandMoredetails.layoutParams.height = 0
                binding.cardExpandMoredetails.requestLayout()
                return true
            }
        })

        binding.imageView9.setOnClickListener { toggleCardExpansion() }
    }

    override fun onResume() {
        super.onResume()

        // In debug builds, do not attempt to resume in-app updates to keep dev experience clean.
        if (!isDebugBuild()) {
            // Resume update if already in progress to prevent bypass
            appUpdateManager.appUpdateInfo
                .addOnSuccessListener { appUpdateInfo ->
                    if (appUpdateInfo.updateAvailability() ==
                        UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    ) {
                        startImmediateUpdate(appUpdateInfo)
                    }
                }
                .addOnFailureListener { throwable ->
                    // In release, just log resume failures.
                    Log.e("MainActivity", "In-app update resume check failed", throwable)
                }
        }
    }

    private fun checkForAppUpdate() {
        val appUpdateInfoTask = appUpdateManager.appUpdateInfo

        appUpdateInfoTask
            .addOnSuccessListener { appUpdateInfo ->
                Log.d(
                    "MainActivity",
                    "In-app update info: availability=${appUpdateInfo.updateAvailability()}, " +
                        "immediateAllowed=${appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)}"
                )
                val isUpdateAvailable =
                    appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                val isImmediateAllowed =
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

                if (isUpdateAvailable && isImmediateAllowed) {
                    // Start the forced immediate update
                    startImmediateUpdate(appUpdateInfo)
                } else {
                    Log.d(
                        "MainActivity",
                        "No immediate update to start (isUpdateAvailable=$isUpdateAvailable, isImmediateAllowed=$isImmediateAllowed)"
                    )
                }
            }
            .addOnFailureListener { throwable ->
                // If update check fails entirely, handle known benign cases gracefully.
                // Do NOT close the app here to avoid unwanted exits on devices with Play issues.
                if (throwable is InstallException &&
                    throwable.errorCode == InstallErrorCode.ERROR_APP_NOT_OWNED
                ) {
                    // Common in debug builds or when app not installed from Play Store.
                    Log.i(
                        "MainActivity",
                        "In-app update not available because app is not owned on this device (debug / sideload install)."
                    )
                } else {
                    Log.e("MainActivity", "In-app update check failed", throwable)
                }
            }
    }

    private fun startImmediateUpdate(appUpdateInfo: AppUpdateInfo) {
        try {
            appUpdateManager.startUpdateFlowForResult(
                appUpdateInfo,
                AppUpdateType.IMMEDIATE,
                this,
                IMMEDIATE_UPDATE_REQUEST_CODE
            )
        } catch (e: IntentSender.SendIntentException) {
            e.printStackTrace()
            // Cannot start update flow; close the app to enforce mandatory update
            finish()
        } catch (e: Exception) {
            e.printStackTrace()
            finish()
        }
    }

    @Deprecated("Required for Play in-app update result handling")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        // In debug builds, ignore in-app update results completely.
        if (isDebugBuild()) return

        if (requestCode == IMMEDIATE_UPDATE_REQUEST_CODE) {
            when (resultCode) {
                Activity.RESULT_OK -> {
                    // Update completed, app will restart with new version
                    Log.d("MainActivity", "In-app update completed successfully")
                }
                Activity.RESULT_CANCELED -> {
                    // User canceled the update; app must not be usable
                    Log.w("MainActivity", "In-app update canceled by user - closing app")
                    finish()
                }
                else -> {
                    // Update failed or other error; log it instead of closing repeatedly.
                    Log.e("MainActivity", "In-app update failed or returned unexpected resultCode=$resultCode")
                }
            }
        }
    }

    private fun toggleCardExpansion() {
        val card = binding.cardExpandMoredetails
        if (isExpanded) {
            collapseCard(card)
            binding.imageView9.animate().rotation(0f).setDuration(300).start()
        } else {
            expandCard(card)
            binding.imageView9.animate().rotation(180f).setDuration(300).start()
        }
        isExpanded = !isExpanded
    }

    private fun expandCard(card: CardView) {
        card.alpha = 0f
        card.layoutParams.height = 0
        card.visibility = View.VISIBLE
        card.requestLayout()
        card.post {
            val heightAnimator = ValueAnimator.ofInt(0, targetHeight).apply {
                duration = 300
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { animator ->
                    card.layoutParams.height = animator.animatedValue as Int
                    card.requestLayout()
                }
            }
            val alphaAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 300
                interpolator = AccelerateDecelerateInterpolator()
                addUpdateListener { animator ->
                    card.alpha = animator.animatedValue as Float
                }
            }
            heightAnimator.start()
            alphaAnimator.start()
        }
    }

    private fun collapseCard(card: CardView) {
        val initialHeight = card.height
        val animator = ValueAnimator.ofInt(initialHeight, 0).apply {
            duration = 300
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { valueAnimator ->
                card.layoutParams.height = valueAnimator.animatedValue as Int
                card.requestLayout()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    card.visibility = View.INVISIBLE
                    card.alpha = 1f
                }
            })
        }
        animator.start()
    }

    private fun openDrawer() {
        binding.drawerLayoutMain.openDrawer(GravityCompat.START)
    }

    private fun handleMenuItemClick(menuItem: MenuItem) {
        when (menuItem.itemId) {
            R.id.item_menu_settings -> navigateTo(Destination.SettingsFragment)
            R.id.item_menu_visitor -> navigateTo(Destination.VisitorsFragment)
            R.id.item_menu_events -> navigateTo(Destination.AttendingEventsFragment)
            R.id.item_menu_facilities -> navigateTo(Destination.BookedFacilitiesFragment)
            R.id.menu_logout -> {
                // Reset menu state on logout
                menuItemsSetup = false
                currentRole = null
                Log.d("MainActivity", "Logout: Reset menu state")
                FirebaseAuth.getInstance().signOut()
                navigateTo(Destination.LoginFragment)
            }
            else -> Toast.makeText(this, "Unknown Item", Toast.LENGTH_SHORT).show()
        }
        binding.drawerLayoutMain.closeDrawer(GravityCompat.START)
    }

    // Using NavController with NavOptions to add fade animations during navigation.
    override fun navigateTo(destination: Destination, sharedElements: Map<View, String>?) {
        // Create fade in/out animations; ensure you have fade_in.xml and fade_out.xml in res/anim folder.
        val navOptions = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.fade_in)
            .setExitAnim(R.anim.fade_out)
            .setPopEnterAnim(R.anim.fragment_pop_enter)
            .setPopExitAnim(R.anim.fade_out)
            .build()

        val navOptionsClearBackStack = NavOptions.Builder()
            .setPopUpTo(R.id.nav_graph, true)
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.fade_in)
            .setExitAnim(R.anim.fade_out)
            .setPopEnterAnim(R.anim.fragment_pop_enter)
            .setPopExitAnim(R.anim.fade_out)
            .build()

        val navOptionsSlide = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.slide_in_right)
            .setExitAnim(R.anim.slide_out_right)
            .setPopEnterAnim(R.anim.fragment_pop_enter)   // No animation for the incoming fragment when popping.
            .setPopExitAnim(R.anim.fragment_pop_exit)   // Current fragment slides to right on pop.
            .build()

        val navOptionsNoAnimation = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.no_animation)
            .setExitAnim(R.anim.no_animation)
            .setPopEnterAnim(R.anim.no_animation)   // No animation for the incoming fragment when popping.
            .setPopExitAnim(R.anim.no_animation)   // Current fragment slides to right on pop.
            .build()


        when (destination) {
            Destination.LoginFragment -> navController.navigate(R.id.action_global_loginFragment, null, navOptionsClearBackStack)
            Destination.RegisterFragment -> navController.navigate(R.id.action_global_registerFragment, null, navOptions)
            Destination.AccountSetupFragment -> navController.navigate(R.id.action_global_accountSetupFragment, null, navOptionsClearBackStack)
            Destination.AccountUpdateFragment -> navController.navigate(R.id.action_global_accountUpdateFragment, null, navOptionsClearBackStack)
            Destination.AccountApprovalFragment -> navController.navigate(R.id.action_global_accountApprovalFragment, null, navOptionsClearBackStack)
            Destination.HomeFragment -> {
                // Prevent navigation to HomeFragment for "Candeur 40" society users
                val societyName = SharedPrefManager.getString("societyName")
                val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)
                if (isCandeur40) {
                    // Redirect to Society Shops instead for Candeur 40 users
                    navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                } else {
                    navController.navigate(R.id.action_global_homeFragment, null, navOptionsClearBackStack)
                }
            }
            Destination.CommunityFragment -> navController.navigate(R.id.action_global_communityFragment, null, navOptions)
            Destination.LocalShops -> {
                // Navigate to LocalShopsFragment (which will handle role-based content)
                // Check authentication first
                val currentUser = FirebaseAuth.getInstance().currentUser
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                val isUserVerified = sharedPref.getBoolean("isUserVerified", false)
                val isProfileCreated = sharedPref.getBoolean("isProfileCreated", false)
                
                if (currentUser == null || !isProfileCreated) {
                    // Not logged in or profile not created - redirect to login
                    binding.loadingContainer.visibility = View.GONE
                    navController.navigate(R.id.action_global_loginFragment, null, navOptionsClearBackStack)
                } else if (!isUserVerified) {
                    // User not verified - redirect to approval screen
                    binding.loadingContainer.visibility = View.GONE
                    navController.navigate(R.id.action_global_accountApprovalFragment, null, navOptionsClearBackStack)
                } else {
                    // User is authenticated and verified
                    val societyName = SharedPrefManager.getString("societyName")
                    
                    // If data is not loaded, show loading and load data
                    if (societyName.isEmpty() && !isDataLoading) {
                        binding.loadingContainer.visibility = View.VISIBLE
                        binding.cardView.visibility = View.GONE
                        binding.bottomNavigationView.visibility = View.GONE
                        
                        // Load user data from Firebase
                        isDataLoading = true
                        verifyUserStatusAndNavigate(currentUser.uid)
                        return@navigateTo
                    }
                    
                    // Data is already loaded or loading - just navigate to fragment
                    // Use navOptions to keep bottom nav visible (same as CommunityFragment)
                    navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                }
            }
            Destination.CityShops -> {
                // Check if user is shop owner - if yes, go directly to shop list, otherwise show categories
                checkUserRoleAndNavigate("City")
            }
            is Destination.ShopCategories -> {
                val bundle = bundleOf("filterType" to destination.filterType)
                navController.navigate(R.id.action_global_shopCategoriesFragment, bundle, navOptionsSlide)
            }
            is Destination.ExploreShops -> {
                val bundle = bundleOf(
                    "filterType" to destination.filterType,
                    "category" to destination.category
                )
                navController.navigate(R.id.action_global_exploreShopsFragment, bundle, navOptionsSlide)
            }
            Destination.BillsFragment -> navController.navigate(R.id.action_global_billsFragment, null, navOptions)
            Destination.BookingsFragment -> navController.navigate(R.id.action_global_bookingsFragment, null, navOptionsSlide)
            Destination.PollsFragment -> navController.navigate(R.id.action_global_pollsFragment, null, navOptionsSlide)
            Destination.EventDetailsFragment -> navController.navigate(R.id.action_global_eventDetailsFragment, null, navOptionsSlide)
            Destination.SettingsFragment -> navController.navigate(R.id.action_global_settingsFragment, null, navOptionsSlide)
            Destination.PayBillsFragment -> navController.navigate(R.id.action_global_payBillsFragment, null, navOptionsSlide)
            Destination.NotificationsFragment -> navController.navigate(R.id.action_global_notificationsFragment, null, navOptionsSlide)
            Destination.VisitorsFragment -> navController.navigate(R.id.action_global_visitorsFragment, null, navOptionsSlide)
            Destination.BookedFacilitiesFragment -> navController.navigate(R.id.action_global_bookedFacilitiesFragment, null, navOptionsSlide)
            Destination.AttendingEventsFragment -> navController.navigate(R.id.action_global_attendingEventsFragment, null, navOptionsSlide)
            Destination.PostDetailsFragment -> navController.navigate(R.id.action_global_postDetailsFragment, null, navOptionsSlide)
            Destination.SearchResultFragment -> navController.navigate(R.id.action_global_searchResultFragment, null, navOptionsSlide)
            Destination.HelpDeskFragment -> navController.navigate(R.id.action_global_helpDeskFragment, null, navOptionsSlide)
            Destination.DailyHelpFragment -> navController.navigate(R.id.action_global_dailyHelpFragment, null, navOptionsSlide)
            Destination.EmergencyNumbersFragment -> navController.navigate(R.id.action_global_emergencyNumbersFragment, null, navOptionsSlide)
            Destination.LocalDirectoryFragment -> navController.navigate(R.id.action_global_localDirectoryFragment, null, navOptionsSlide)
            Destination.SocietyResidentsFragment -> navController.navigate(R.id.action_global_societyResidentsFragment, null, navOptionsSlide)
            Destination.VehiclesParkedFragment -> navController.navigate(R.id.action_global_vehiclesParkedFragment, null, navOptionsSlide)
            Destination.NewPostFragment -> navController.navigate(R.id.action_global_newPostFragment, null, navOptionsSlide)
            is Destination.CreateShopFragment -> {
                val bundle = bundleOf("shopType" to destination.shopType)
                navController.navigate(R.id.action_global_createShopFragment, bundle, navOptionsSlide)
            }
            Destination.MyShopOwner -> navController.navigate(R.id.action_global_shopDetailsOwnerFragment, null, navOptionsSlide)
            is Destination.ShopOrders -> {
                val bundle = bundleOf("shopId" to destination.shopId)
                navController.navigate(R.id.action_global_shopOrdersFragment, bundle, navOptionsSlide)
            }
            is Destination.ShopOrderDetails -> {
                val bundle = bundleOf(
                    "shopId" to destination.shopId,
                    "orderId" to destination.orderId
                )
                navController.navigate(R.id.action_global_shopOrderDetailsFragment, bundle, navOptionsSlide)
            }
            Destination.CustomerOrders -> navController.navigate(R.id.action_global_customerOrdersFragment, null, navOptionsSlide)
            Destination.Cart -> navController.navigate(R.id.action_global_cartFragment, null, navOptionsSlide)
            Destination.EditShop -> navController.navigate(R.id.editShopFragment, null, navOptionsSlide)
            is Destination.AddEditProduct -> {
                val bundle = bundleOf(
                    "shopId" to destination.shopId,
                    "productId" to destination.productId
                )
                navController.navigate(R.id.action_global_addEditProductFragment, bundle, navOptionsSlide)
            }
            is Destination.ProductList -> {
                val bundle = bundleOf("shopId" to destination.shopId)
                navController.navigate(R.id.action_global_productListFragment, bundle, navOptionsSlide)
            }
            is Destination.ProductDetails -> {
                val bundle = bundleOf(
                    "shopId" to destination.shopId,
                    "productId" to destination.productId
                )
                navController.navigate(R.id.action_global_productDetailsFragment, bundle, navOptionsSlide)
            }
            Destination.RequestFoodFragment -> navController.navigate(R.id.action_global_requestFoodFragment, null, navOptionsSlide)
        }
    }

    private fun checkUserRoleAndNavigate(filterType: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        
        // Create nav options for tab navigation
        val navOptionsForTab = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setRestoreState(true)
            .setEnterAnim(R.anim.fade_in)
            .setExitAnim(R.anim.fade_out)
            .setPopEnterAnim(R.anim.fragment_pop_enter)
            .setPopExitAnim(R.anim.fade_out)
            .build()
            
        if (uid == null) {
            // Not logged in - show categories (default flow)
            val bundle = bundleOf("filterType" to filterType)
            navController.navigate(R.id.action_global_shopCategoriesFragment, bundle, navOptionsForTab)
            return
        }
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { snapshot ->
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            
            val isApprovedShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))
            
            if (isApprovedShopOwner) {
                // Shop owner: Navigate directly to shop list (no category filter, shows all shops)
                val bundle = bundleOf(
                    "filterType" to filterType,
                    "category" to "" // Empty category means show all shops
                )
                navController.navigate(R.id.action_global_exploreShopsFragment, bundle, navOptionsForTab)
            } else {
                // Regular user or tenant: Show category grid first
                val bundle = bundleOf("filterType" to filterType)
                navController.navigate(R.id.action_global_shopCategoriesFragment, bundle, navOptionsForTab)
            }
        }.addOnFailureListener {
            // On error, default to category grid
            val bundle = bundleOf("filterType" to filterType)
            navController.navigate(R.id.action_global_shopCategoriesFragment, bundle, navOptionsForTab)
        }
    }

    private fun verifyUserStatusAndNavigate(uid: String) {
        // CRITICAL: Reset menu state when a new user logs in
        // This ensures the menu is properly updated for the new user's role
        menuItemsSetup = false
        currentRole = null
        Log.d("MainActivity", "verifyUserStatusAndNavigate: Reset menu state for new user login")
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {
                val statusRaw = (dataSnapshot.child("status").value as? String) ?: ""
                val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                val roleResolution = RoleRouter.resolve(roleRaw, statusRaw)
                val role = roleResolution.roleLower
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                
                // Load and save all user data to SharedPreferences
                val societyId = dataSnapshot.child("societyId").value?.toString() ?: ""
                SharedPrefManager.putString("societyId", societyId)
                SharedPrefManager.putString("userName", dataSnapshot.child("name").value?.toString() ?: "")
                SharedPrefManager.putString("userId", uid) // Save userId for FCM token management
                val societyNameValue = (dataSnapshot.child("societyName").value as? String) ?: ""
                if (societyNameValue.isNotEmpty()) {
                    SharedPrefManager.putString("societyName", societyNameValue)
                }
                SharedPrefManager.putString(
                    "flatDetails",
                    (dataSnapshot.child("block").value?.toString() ?: "") + " ${dataSnapshot.child("apartment_no").value?.toString() ?: ""}"
                )
                SharedPrefManager.putString("contactNo", dataSnapshot.child("contact_no").value?.toString() ?: "")
                
                // Update local variables
                userName = SharedPrefManager.getString("userName")
                societyName = SharedPrefManager.getString("societyName")
                flatDetails = SharedPrefManager.getString("flatDetails")
                contactNo = SharedPrefManager.getString("contactNo")
                
                // Update app bar UI with loaded data
                binding.textViewName.text = userName
                binding.textView18.text = "$societyName $flatDetails"
                binding.textView19.text = contactNo
                
                // Tenant, Owner, and Chef roles can login without approval, others need "Approved" status
                val canLogin = roleResolution.canLogin
                
                if (canLogin) {
                    // User can login - update SharedPreferences and navigate appropriately
                    val editor = sharedPref.edit()
                    editor.putBoolean("isUserVerified", true)
                    editor.putBoolean("isProfileCreated", true)
                    editor.apply()
                    
                    // CRITICAL: Register for FCM notifications and save token
                    if (societyId.isNotEmpty() && uid.isNotEmpty()) {
                        notificationScope.launch {
                            try {
                                // Subscribe to society topic
                                FCMTokenManager.subscribeToSocietyTopic(societyId)
                                
                                // Generate and save FCM token
                                val token = FCMTokenManager.generateAndSaveToken(societyId, uid)
                                if (token != null) {
                                    Log.d("MainActivity", "✅ FCM token registered successfully for user: $uid")
                                } else {
                                    Log.e("MainActivity", "❌ Failed to register FCM token for user: $uid")
                                }
                            } catch (e: Exception) {
                                Log.e("MainActivity", "❌ Error registering FCM token", e)
                            }
                        }
                    } else {
                        Log.w("MainActivity", "⚠️ Cannot register FCM token: societyId or userId is empty")
                    }
                    
                    // NOTE: Chef-specific dashboard is currently disabled in the user app.
                    // Even if a user has role == "chef", we keep them in the regular tenant flow.
                    // Update bottom navigation AFTER data is loaded and UI is updated
                    // This will set up menu items visibility (Home, My Orders) based on role and society
                    // Pass the role to setupBottomNavigationForSociety so it can set orders visibility immediately
                    // IMPORTANT: Set up menu items BEFORE showing UI to ensure visibility is correct
                    setupBottomNavigationForSociety(role)
                    
                    // Show app bar and bottom navigation, hide loading
                    // Note: setupOrdersMenuItemVisibility is called inside setupBottomNavigationForSociety
                    // Menu items should already be set up with correct visibility
                    showMainUI()
                    
                    // CRITICAL: Enforce menu item visibility AFTER UI is shown using post()
                    // This ensures the visibility is applied when the bottom navigation is actually visible
                    // This is essential for first-time login to work correctly
                    binding.bottomNavigationView.post {
                        val ordersMenuItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
                        if (ordersMenuItem != null && role != null) {
                            val roleLower = role.trim().lowercase()
                            val shouldShowOrders = when (roleLower) {
                                "tenant", "admin", "owner" -> true
                                "shop_owner" -> false
                                else -> false
                            }
                            // Always enforce the correct visibility based on role - this is the source of truth
                            ordersMenuItem.isVisible = shouldShowOrders
                            Log.d("MainActivity", "Orders menu item visibility enforced in post() after UI shown: $shouldShowOrders (role: $roleLower)")
                        } else if (ordersMenuItem != null && role == null) {
                            Log.w("MainActivity", "Role is null when enforcing menu item visibility - this should not happen after login")
                        }
                    }
                    
                    // Reset loading flag
                    isDataLoading = false
                    
                    // Navigate directly to LocalShopsFragment without calling navigateTo() again
                    // This prevents infinite loops - we already have the data loaded
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing && !isDestroyed) {
                        navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                    } else {
                        Log.w("MainActivity", "Skipping navigation to LocalShopsFragment; activity not in a valid state")
                    }
                } else {
                    // User is not approved - ensure SharedPreferences reflects this and navigate to approval screen
                    val editor = sharedPref.edit()
                    editor.putBoolean("isUserVerified", false)
                    editor.putBoolean("isProfileCreated", true)
                    editor.apply()
                    
                    // Update bottom navigation even for unapproved users (in case they get approved)
                    // This will set up menu items visibility (Home, My Orders) based on role and society
                    // Pass the role to set orders visibility immediately
                    setupBottomNavigationForSociety(role)
                    
                    // Show app bar and bottom navigation, hide loading
                    // Note: setupOrdersMenuItemVisibility is called inside setupBottomNavigationForSociety
                    showMainUI()
                    
                    // Reset loading flag
                    isDataLoading = false
                    
                    navigateTo(Destination.AccountApprovalFragment)
                }
            } else {
                // Profile doesn't exist - hide loading and navigate to account setup
                isDataLoading = false
                binding.loadingContainer.visibility = View.GONE
                navigateTo(Destination.AccountSetupFragment)
            }
        }.addOnFailureListener { exception ->
            Log.e("TAG", "verifyUserStatusAndNavigate: Failed to retrieve data", exception)
            // Reset loading flag on error
            isDataLoading = false
            
            // On error, check SharedPreferences as fallback
            val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
            val isUserVerified = sharedPref.getBoolean("isUserVerified", false)
            
            // Try to restore UI from SharedPreferences
            userName = SharedPrefManager.getString("userName")
            societyName = SharedPrefManager.getString("societyName")
            flatDetails = SharedPrefManager.getString("flatDetails")
            contactNo = SharedPrefManager.getString("contactNo")
            
            if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                binding.textViewName.text = userName
                binding.textView18.text = "$societyName $flatDetails"
                binding.textView19.text = contactNo
                // Update bottom navigation before navigating
                // This will set up menu items visibility (Home, My Orders) based on role and society
                setupBottomNavigationForSociety()
                // Show app bar and bottom navigation, hide loading
                // Note: setupOrdersMenuItemVisibility is called inside setupBottomNavigationForSociety
                showMainUI()
            } else {
                // No data available - hide loading
                binding.loadingContainer.visibility = View.GONE
            }
            
            if (isUserVerified) {
                // Navigate directly to fragment to avoid loop
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing && !isDestroyed) {
                    navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                } else {
                    Log.w("MainActivity", "Skipping navigation to LocalShopsFragment in error handler; activity not in a valid state")
                }
            } else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isFinishing && !isDestroyed) {
                navigateTo(Destination.AccountApprovalFragment)
            } else {
                Log.w("MainActivity", "Skipping navigation to AccountApprovalFragment in error handler; activity not in a valid state")
            }
        }
    }
    
    private fun showMainUI() {
        // Hide loading container
        binding.loadingContainer.visibility = View.GONE
        // Show app bar and bottom navigation
        binding.cardView.visibility = View.VISIBLE
        binding.bottomNavigationView.visibility = View.VISIBLE
        // Note: Menu items visibility should already be set correctly by setupBottomNavigationForSociety()
        // Don't modify menu items here to avoid conflicts
    }

    private fun setupBottomNavigationForSociety(role: String? = null) {
        // Determine which menu to use based on role
        val roleLower = role?.trim()?.lowercase() ?: ""
        
        // CRITICAL: Always update menu if role is provided and different from current role
        // This ensures menu switches correctly when switching between users
        val roleChanged = role != null && roleLower != currentRole
        val initialRoleFetch = role != null && currentRole == null
        
        // Allow menu update if:
        // 1. Menu hasn't been set up yet, OR
        // 2. Role is provided and different from current role (role changed), OR
        // 3. Current role is null but we now have a role (initial role fetch)
        if (menuItemsSetup && !roleChanged && !initialRoleFetch) {
            Log.d("MainActivity", "setupBottomNavigationForSociety: Already set up with role=$currentRole, skipping (new role=$roleLower)")
            return
        }
        
        // Update current role if provided
        if (role != null) {
            val previousRole = currentRole
            currentRole = roleLower
            if (previousRole != null && previousRole != roleLower) {
                Log.d("MainActivity", "setupBottomNavigationForSociety: Role changed from $previousRole to $roleLower - updating menu")
                // Force menu update when role changes
                menuItemsSetup = false
            } else if (previousRole == null) {
                Log.d("MainActivity", "setupBottomNavigationForSociety: Setting up menu with role=$roleLower (initial setup)")
            }
        }
        
        val isShopOwner = roleLower == "shop_owner"
        
        Log.d("MainActivity", "setupBottomNavigationForSociety: isShopOwner=$isShopOwner, roleLower=$roleLower, menuItemsSetup=$menuItemsSetup")
        
        // Switch menu based on role
        // CRITICAL: Always clear and re-inflate to ensure clean menu state
        binding.bottomNavigationView.menu.clear()
        
        if (isShopOwner) {
            // Shop owner menu: Home, Society Shop, City Shop, My Shop Orders
            binding.bottomNavigationView.inflateMenu(R.menu.menu_bottom_shop_owner)
            Log.d("MainActivity", "✓ Switched to SHOP OWNER menu (menu_bottom_shop_owner.xml)")
            
            // Verify menu item exists
            val shopOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.shopOrdersMenuItem)
            val customerOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
            
            if (shopOrdersItem != null) {
                shopOrdersItem.isEnabled = true
                shopOrdersItem.isVisible = true
                Log.d("MainActivity", "✓ Shop Orders menu item found and visible")
            } else {
                Log.e("MainActivity", "✗ ERROR: Shop Orders menu item NOT FOUND in menu!")
            }
            
            // Ensure customer orders item is NOT in shop owner menu
            if (customerOrdersItem != null) {
                Log.e("MainActivity", "✗ ERROR: Customer Orders item found in shop owner menu - should not be here!")
            }
        } else {
            // Regular user menu: Home, Society Shop, City Shop, My Orders
            binding.bottomNavigationView.inflateMenu(R.menu.menu_bottom)
            Log.d("MainActivity", "✓ Switched to REGULAR USER menu (menu_bottom.xml)")
            
            // Verify menu item exists
            val customerOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
            val shopOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.shopOrdersMenuItem)
            
            if (customerOrdersItem != null) {
                Log.d("MainActivity", "✓ Customer Orders menu item found")
            } else {
                Log.e("MainActivity", "✗ ERROR: Customer Orders menu item NOT FOUND in menu!")
            }
            
            // Ensure shop orders item is NOT in regular user menu
            if (shopOrdersItem != null) {
                Log.e("MainActivity", "✗ ERROR: Shop Orders item found in regular user menu - should not be here!")
            }
        }
        
        // Hide Home fragment menu item for "Candeur 40" society users
        val societyName = SharedPrefManager.getString("societyName")
        val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)
        
        Log.d("MainActivity", "setupBottomNavigationForSociety: societyName='$societyName', isCandeur40=$isCandeur40, role=$roleLower")
        
        val homeMenuItem = binding.bottomNavigationView.menu.findItem(R.id.homeFragment)
        if (homeMenuItem != null) {
            if (isCandeur40) {
                // Hide the Home menu item from bottom navigation immediately
                homeMenuItem.isVisible = false
                Log.d("MainActivity", "Home fragment hidden for Candeur 40")
            } else {
                // Show the Home menu item for other societies
                homeMenuItem.isVisible = true
                Log.d("MainActivity", "Home fragment visible for other societies")
            }
        } else {
            Log.w("MainActivity", "Home menu item not found in bottom navigation")
        }
        
        // Setup "Request Food" menu item visibility - only for tenants
        val requestFoodMenuItem = binding.bottomNavigationView.menu.findItem(R.id.requestFoodFragment)
        if (requestFoodMenuItem != null) {
            // Hide Request Food for now as chef-related features are disabled in the user app
            requestFoodMenuItem.isVisible = false
            Log.d("MainActivity", "Request Food menu item hidden (chef features disabled)")
        }
        
        // For regular users, setup "My Orders" menu item visibility
        // Shop owners don't have this menu item (they have "My Shop Orders" instead)
        if (!isShopOwner) {
            // Setup "My Orders" menu item visibility based on user role
            // If role is provided, set it immediately (synchronous), otherwise fetch async
            if (role != null) {
                setupOrdersMenuItemVisibility(role)
            } else {
                setupOrdersMenuItemVisibility()
                // Don't mark as set up yet if we don't have a role - wait for async fetch
            }
        } else {
            // For shop owners, mark as set up only if we have a role
            if (role != null) {
                menuItemsSetup = true
                Log.d("MainActivity", "Menu setup complete for shop owner with role=$roleLower")
            } else {
                Log.d("MainActivity", "Menu setup deferred for shop owner - waiting for role")
            }
        }
    }
    
    private fun hideMenuItemsUntilDataLoaded() {
        // Hide menu items immediately to prevent brief appearance
        // Try to hide both menu items (they may not exist yet depending on which menu is loaded)
        val ordersMenuItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
        ordersMenuItem?.isVisible = false
        
        val shopOrdersMenuItem = binding.bottomNavigationView.menu.findItem(R.id.shopOrdersMenuItem)
        shopOrdersMenuItem?.isVisible = false
        
        // Check if we can determine society name from SharedPreferences immediately
        val societyName = SharedPrefManager.getString("societyName")
        if (societyName.isNotEmpty()) {
            val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)
            val homeMenuItem = binding.bottomNavigationView.menu.findItem(R.id.homeFragment)
            if (isCandeur40) {
                homeMenuItem?.isVisible = false
            }
        }
        // If society name is not loaded yet, setupBottomNavigationForSociety will handle it after data loads
        
        // Also check if we can determine user role immediately from SharedPreferences or Firebase
        // This helps for shop owners to hide "My Orders" immediately
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            // Try to get role from the data we already have in verifyUserStatusAndNavigate
            // If not available, setupOrdersMenuItemVisibility will handle it async
        }
    }
    
    private fun setupOrdersMenuItemVisibility(role: String? = null) {
        val ordersMenuItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
        if (ordersMenuItem == null) {
            Log.w("MainActivity", "Orders menu item not found in bottom navigation")
            menuItemsSetup = true // Mark as set up even if menu item not found
            return
        }
        
        // If role is provided, set visibility immediately (synchronous)
        if (role != null) {
            val roleLower = role.trim().lowercase()
            val shouldShowOrders = when (roleLower) {
                "tenant", "admin", "owner" -> true
                "shop_owner" -> false
                else -> false
            }
            
            // CRITICAL: Set visibility based on role - this is the single source of truth
            ordersMenuItem.isVisible = shouldShowOrders
            menuItemsSetup = true
            
            Log.d("MainActivity", "Orders menu item visibility (sync): $shouldShowOrders (role: $roleLower)")
            
            // Use post() to ensure visibility is applied after the view is laid out
            // This is critical when bottom nav might not be visible yet
            binding.bottomNavigationView.post {
                // Re-apply visibility to ensure it's set correctly after view is visible
                val menuItem = binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
                if (menuItem != null) {
                    menuItem.isVisible = shouldShowOrders
                    Log.d("MainActivity", "Orders menu item visibility re-applied in post(): $shouldShowOrders (role: $roleLower)")
                }
            }
            
            return
        }
        
        // Hide immediately before async call
        ordersMenuItem.isVisible = false
        
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            ordersMenuItem.isVisible = false
            menuItemsSetup = true // Mark as set up
            return
        }
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(currentUser.uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists()) {
                val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                val role = roleRaw.trim().lowercase()
                
                // CRITICAL: If role is shop_owner, we need to switch to shop owner menu
                // This ensures the correct menu is displayed when role is fetched asynchronously
                if (role == "shop_owner") {
                    Log.d("MainActivity", "Role fetched async: shop_owner - switching to shop owner menu")
                    setupBottomNavigationForSociety(role)
                    return@addOnSuccessListener
                }
                
                // Show "My Orders" for tenant, admin, and owner roles
                // Hide it for shop_owner role
                val shouldShowOrders = when (role) {
                    "tenant", "admin", "owner" -> true
                    "shop_owner" -> false
                    else -> false
                }
                
                ordersMenuItem.isVisible = shouldShowOrders
                menuItemsSetup = true // Mark as set up after async call completes
                currentRole = role // Update current role
                Log.d("MainActivity", "Orders menu item visibility (async): $shouldShowOrders (role: $role)")
            } else {
                ordersMenuItem.isVisible = false
                menuItemsSetup = true // Mark as set up
            }
        }.addOnFailureListener {
            Log.e("MainActivity", "Failed to check user role for orders menu visibility")
            ordersMenuItem.isVisible = false
            menuItemsSetup = true // Mark as set up even on failure
        }
    }

    private fun checkUserProfile(uid: String) {
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {


                SharedPrefManager.putString("societyId", dataSnapshot.child("societyId").value.toString())
                SharedPrefManager.putString("userName", dataSnapshot.child("name").value.toString())
                SharedPrefManager.putString("societyName", dataSnapshot.child("societyName").value.toString())
                SharedPrefManager.putString(
                    "flatDetails",
                    dataSnapshot.child("block").value.toString() + " ${dataSnapshot.child("apartment_no").value.toString()}"
                )
                SharedPrefManager.putString("contactNo", dataSnapshot.child("contact_no").value.toString())

                userName = SharedPrefManager.getString("userName")
                societyName = SharedPrefManager.getString("societyName")
                flatDetails = SharedPrefManager.getString("flatDetails")
                contactNo = SharedPrefManager.getString("contactNo")

                binding.textViewName.text = userName
                binding.textView18.text = "$societyName $flatDetails"
                binding.textView19.text = contactNo
                
                // Get role from dataSnapshot if available
                val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                val role = roleRaw.trim().lowercase()
                
                // Update bottom navigation after profile is loaded
                // This will set up menu items visibility (Home, My Orders) based on role and society
                // Pass the role to set orders visibility immediately
                setupBottomNavigationForSociety(role)
                
                // Show app bar and bottom navigation, hide loading
                // Note: setupOrdersMenuItemVisibility is called inside setupBottomNavigationForSociety
                showMainUI()

            } else {
                Log.d("TAG", "checkUserProfile: Name does not exist, navigating to AccountSetupFragment")
                // Hide loading container if profile doesn't exist
                binding.loadingContainer.visibility = View.GONE
            }
        }.addOnFailureListener { exception ->
            Log.e("TAG", "checkUserProfile: Failed to retrieve data", exception)
            // Hide loading container on error
            binding.loadingContainer.visibility = View.GONE
            Snackbar.make(binding.root, "Error: Unable to verify profile information.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Handle navigation when app is opened from a notification
     */
    private fun handleNotificationNavigation(intent: android.content.Intent?) {
        val screen = intent?.getStringExtra("notification_screen")
        val shopId = intent?.getStringExtra("notification_shopId")
        
        if (screen != null) {
            when (screen) {
                "shop_orders" -> {
                    // Navigate to shop orders page
                    shopId?.let {
                        navigateTo(Destination.ShopOrders(it))
                    }
                }
                "customer_orders" -> {
                    // Navigate to customer orders page
                    navigateTo(Destination.CustomerOrders)
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "announcements_channel",
                "Announcements",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { 
                description = "Notifications for orders, announcements, and updates"
                enableVibration(true)
                enableLights(true)
            }
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            Log.d("MainActivity", "✅ Notification channel created: announcements_channel")
        }
    }
    
    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            if (!notificationManager.areNotificationsEnabled()) {
                Log.d("MainActivity", "Requesting notification permission")
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                Log.d("MainActivity", "✅ Notification permission already granted")
            }
        } else {
            // For Android 12 and below, notifications are enabled by default
            Log.d("MainActivity", "Android version < 13, notifications enabled by default")
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Handle notification navigation when app is already running
        handleNotificationNavigation(intent)
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Log.d("MainActivity", "Notification permission granted")
        } else {
            Log.d("MainActivity", "Notification permission denied")
        }
    }
}
