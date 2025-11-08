package com.livein.tenant

import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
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
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.GravityCompat
import androidx.core.os.bundleOf
import androidx.drawerlayout.widget.DrawerLayout
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity(), AppNavigator {

    private lateinit var binding: ActivityMainBinding
    private var isExpanded = false
    private var targetHeight = 0
    private lateinit var userName: String
    private lateinit var societyName: String
    private lateinit var flatDetails: String
    private lateinit var contactNo: String
    private val navController: NavController by lazy {
        (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment).navController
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installSplashScreen()
        createNotificationChannel()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Intercept bottom navigation to check authentication before allowing navigation
        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            // Check if user is trying to navigate to LocalShops (Society Shops)
            if (item.itemId == R.id.localShopsFragment) {
                val currentUser = FirebaseAuth.getInstance().currentUser
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                val isUserVerified = sharedPref.getBoolean("isUserVerified", false)
                
                if (currentUser == null || !isUserVerified) {
                    // User not authenticated or not verified - redirect to approval screen
                    navController.navigate(R.id.action_global_accountApprovalFragment, null, navOptionsClearBackStack)
                    false // Prevent default navigation
                } else {
                    // User is verified - allow default navigation via setupWithNavController
                    true
                }
            } else {
                // For other items, allow default navigation
                true
            }
        }
        
        // Setup BottomNavigationView with NavController (this will handle navigation when listener returns true)
        binding.bottomNavigationView.setupWithNavController(navController)

        // Listen for destination changes to update UI visibility (drawer, toolbar, bottom nav, etc.)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            // List destination IDs where UI should be hidden.
            val showToolAndNavBar = destination.id in listOf(
                R.id.homeFragment,
                // R.id.communityFragment, // Hidden from bottom navigation
                R.id.localShopsFragment,
                R.id.cityShopsFragment,
                // R.id.billsFragment // Hidden from bottom navigation

            )
            if (showToolAndNavBar) {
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

        userName = SharedPrefManager.getString("userName")
        societyName = SharedPrefManager.getString("societyName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        contactNo = SharedPrefManager.getString("contactNo")

        if (userName.isEmpty()) {
            FirebaseAuth.getInstance().currentUser?.uid?.let { checkUserProfile(it) }
        } else {
            binding.textViewName.text = userName
            binding.textView18.text = "$societyName $flatDetails"
            binding.textView19.text = contactNo
        }

        if (savedInstanceState == null) {
            // Check if app was opened from a notification
            handleNotificationNavigation(intent)
            if (intent.extras?.getString("notification_screen") == null) {
                // Check if user is already logged in - verify with database, not just SharedPreferences
                val currentUser = FirebaseAuth.getInstance().currentUser
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                val isProfileCreated = sharedPref.getBoolean("isProfileCreated", false)
                
                if (currentUser != null && isProfileCreated) {
                    // Verify user status from database (not just SharedPreferences which might be stale)
                    verifyUserStatusAndNavigate(currentUser.uid)
                } else {
                    // User not logged in - navigate to login
                    navigateTo(Destination.LoginFragment)
                }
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
            Destination.HomeFragment -> navController.navigate(R.id.action_global_homeFragment, null, navOptionsClearBackStack)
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
                    navController.navigate(R.id.action_global_loginFragment, null, navOptionsClearBackStack)
                } else if (!isUserVerified) {
                    // User not verified - redirect to approval screen
                    navController.navigate(R.id.action_global_accountApprovalFragment, null, navOptionsClearBackStack)
                } else {
                    // User is authenticated and verified - navigate to LocalShopsFragment with bottom nav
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
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {
                val status = (dataSnapshot.child("status").value as? String) ?: ""
                val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
                
                if (status.equals("Approved", ignoreCase = true)) {
                    // User is approved - update SharedPreferences and navigate to Society Shops
                    val editor = sharedPref.edit()
                    editor.putBoolean("isUserVerified", true)
                    editor.apply()
                    navigateTo(Destination.LocalShops)
                } else {
                    // User is not approved - ensure SharedPreferences reflects this and navigate to approval screen
                    val editor = sharedPref.edit()
                    editor.putBoolean("isUserVerified", false)
                    editor.apply()
                    navigateTo(Destination.AccountApprovalFragment)
                }
            } else {
                // Profile doesn't exist - navigate to account setup
                navigateTo(Destination.AccountSetupFragment)
            }
        }.addOnFailureListener { exception ->
            Log.e("TAG", "verifyUserStatusAndNavigate: Failed to retrieve data", exception)
            // On error, check SharedPreferences as fallback
            val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)
            val isUserVerified = sharedPref.getBoolean("isUserVerified", false)
            if (isUserVerified) {
                navigateTo(Destination.LocalShops)
            } else {
                navigateTo(Destination.AccountApprovalFragment)
            }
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

            } else {
                Log.d("TAG", "checkUserProfile: Name does not exist, navigating to AccountSetupFragment")
            }
        }.addOnFailureListener { exception ->
            Log.e("TAG", "checkUserProfile: Failed to retrieve data", exception)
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
        val channel = NotificationChannel(
            "announcements_channel",
            "Announcements",
            NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "New society announcements" }
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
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
