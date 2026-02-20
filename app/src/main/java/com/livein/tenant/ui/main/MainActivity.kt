package com.livein.tenant.ui.main

import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.R
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.navigation.RoleRouter
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.data.session.SessionGatekeeper
import com.livein.tenant.databinding.ActivityMainBinding
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.firebase.utils.FirebaseModule
import com.livein.tenant.home.data.UploadStateManager
import com.livein.tenant.home.payment.RazorpayCallbackHost
import com.livein.tenant.navigation.coordinators.MenuController
import com.livein.tenant.navigation.coordinators.NotificationNavigator
import com.livein.tenant.navigation.coordinators.UIChromeController
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MainActivity :
        AppCompatActivity(), AppNavigator, PaymentResultWithDataListener, RazorpayCallbackHost {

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

    // Listener for Razorpay callbacks
    private var paymentResultListener: PaymentResultWithDataListener? = null

    override fun setPaymentResultListener(listener: PaymentResultWithDataListener?) {
        this.paymentResultListener = listener
    }

    override fun removePaymentResultListener() {
        this.paymentResultListener = null
    }

    private val navController: NavController by lazy {
        (supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment)
                .navController
    }

    companion object {
        private const val IMMEDIATE_UPDATE_REQUEST_CODE = 1001
    }

    // Helper functions to safely access Firebase
    private fun getFirebaseAuth(): FirebaseAuth? {
        return if (FirebaseModule.isFirebaseInitialized()) {
            try {
                FirebaseAuth.getInstance()
            } catch (e: IllegalStateException) {
                Log.w("MainActivity", "Firebase Auth not available", e)
                null
            }
        } else {
            null
        }
    }

    private fun getFirebaseDatabase(): FirebaseDatabase? {
        return if (FirebaseModule.isFirebaseInitialized()) {
            try {
                FirebaseDatabase.getInstance()
            } catch (e: IllegalStateException) {
                Log.w("MainActivity", "Firebase Database not available", e)
                null
            }
        } else {
            null
        }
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

    @SuppressLint("UseKtx", "SetTextI18n")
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
            MenuController.handleSelection(
                    activity = this,
                    item = item,
                    binding = binding,
                    navController = navController,
                    navOptions = navOptions,
                    navOptionsClearBackStack = navOptionsClearBackStack
            )
        }

        // Listen for destination changes to update UI visibility (drawer, toolbar, bottom nav,
        // etc.)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val societyName = SharedPrefManager.getString("societyName")

            if (destination.id == R.id.localShopsFragment && !isDataLoading) {
                val currentUser = getFirebaseAuth()?.currentUser
                if (currentUser != null && societyName.isEmpty()) {
                    binding.loadingContainer.visibility = View.VISIBLE
                    binding.cardView.visibility = View.GONE
                    binding.bottomNavigationView.visibility = View.GONE

                    if (!isDataLoading) {
                        isDataLoading = true
                        verifyUserStatusAndNavigate(currentUser.uid)
                        return@addOnDestinationChangedListener
                    }
                }
            }

            if (societyName.isEmpty() && binding.loadingContainer.isVisible) {
                return@addOnDestinationChangedListener
            }

            val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)

            if (destination.id == R.id.homeFragment && isCandeur40) {
                navController.navigate(R.id.action_global_localShopsFragment, null, navOptions)
                return@addOnDestinationChangedListener
            }

            val baseDestinations =
                    listOf(
                            R.id.localShopsFragment,
                            R.id.cityShopsFragment,
                            R.id.customerOrdersFragment,
                            R.id.requestFoodFragment,
                            R.id.shopOrdersFragment,
                            R.id.shopOrderDetailsFragment,
                            R.id.socialFeedFragment,
                            R.id.messMenuFragment
                    )

            val showToolAndNavBar =
                    if (isCandeur40) baseDestinations else baseDestinations + R.id.homeFragment
            val shouldShow = destination.id in showToolAndNavBar

            val visibility =
                    UIChromeController.DestinationVisibility(
                            showAppBarAndBottomNav = shouldShow,
                            showCardExpand = false,
                            lockDrawer = !shouldShow
                    )

            if (shouldShow) {
                val userName = SharedPrefManager.getString("userName")
                val flatDetails = SharedPrefManager.getString("flatDetails")
                val contactNo = SharedPrefManager.getString("contactNo")

                if (!menuItemsSetup && userName.isNotEmpty() && societyName.isNotEmpty()) {
                    val currentUser = getFirebaseAuth()?.currentUser
                    if (currentUser != null) {
                        getFirebaseDatabase()
                                ?.getReference("users")
                                ?.child(currentUser.uid)
                                ?.get()
                                ?.addOnSuccessListener { dataSnapshot ->
                                    if (dataSnapshot.exists()) {
                                        val roleRaw =
                                                (dataSnapshot.child("role").value as? String) ?: ""
                                        val role = roleRaw.trim().lowercase()
                                        setupBottomNavigationForSociety(role)
                                    } else {
                                        setupBottomNavigationForSociety()
                                    }
                                }
                                ?.addOnFailureListener { setupBottomNavigationForSociety() }
                    } else {
                        setupBottomNavigationForSociety()
                    }
                } else if (!menuItemsSetup) {
                    setupBottomNavigationForSociety()
                }

                if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                    binding.textViewName.text = userName
                    binding.textView18.text = "$societyName $flatDetails"
                    binding.textView19.text = contactNo

                    binding.cardView.post {
                        binding.textViewName.text = userName
                        binding.textView18.text = "$societyName $flatDetails"
                        binding.textView19.text = contactNo
                    }
                } else {
                    val currentUser = getFirebaseAuth()?.currentUser
                    if (currentUser != null && binding.loadingContainer.visibility == View.VISIBLE
                    ) {
                        verifyUserStatusAndNavigate(currentUser.uid)
                        return@addOnDestinationChangedListener
                    }
                }
            }

            UIChromeController.applyDestinationVisibility(binding, visibility)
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
            // Check if app was opened from a deep link
            val deepLinkHandled = handleDeepLink(intent)
            // Check if app was opened from a notification (only if deep link wasn't handled)
            if (!deepLinkHandled) {
                handleNotificationNavigation(intent)
            }
            if (intent.extras?.getString("notification_screen") == null && !deepLinkHandled) {
                // Check if user is already logged in - verify with database, not just
                // SharedPreferences
                val currentUser = getFirebaseAuth()?.currentUser
                val isProfileCreated = SharedPrefManager.isProfileCreated()
                val isUserVerified = SharedPrefManager.isUserVerified()

                val launchAction =
                        SessionGatekeeper.decideOnLaunch(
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
                // This will set up menu items visibility (Home, My Orders) based on role and
                // society
                setupBottomNavigationForSociety()
                // Show app bar and bottom navigation, hide loading
                // Note: setupOrdersMenuItemVisibility is called inside
                // setupBottomNavigationForSociety
                showMainUI()
            } else {
                // If data not in SharedPreferences, fetch from Firebase
                getFirebaseAuth()?.currentUser?.uid?.let { checkUserProfile(it) }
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

        binding.cardExpandMoredetails.viewTreeObserver.addOnPreDrawListener(
                object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        binding.cardExpandMoredetails.viewTreeObserver.removeOnPreDrawListener(this)
                        binding.cardExpandMoredetails.measure(
                                View.MeasureSpec.makeMeasureSpec(
                                        binding.cardExpandMoredetails.width,
                                        View.MeasureSpec.EXACTLY
                                ),
                                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                        )
                        targetHeight = 200
                        binding.cardExpandMoredetails.layoutParams.height = 0
                        binding.cardExpandMoredetails.requestLayout()
                        return true
                    }
                }
        )

        binding.imageView9.setOnClickListener { toggleCardExpansion() }

        // Observe upload state for progress bar
        observeUploadState()
    }

    private fun observeUploadState() {
        UploadStateManager.uploadState.observe(this) { state ->
            val progressCard = binding.root.findViewById<CardView>(R.id.uploadProgressCard)
            val progressBar =
                    binding.root.findViewById<android.widget.ProgressBar>(R.id.progressBarUpload)
            val tvStatus = binding.root.findViewById<android.widget.TextView>(R.id.tvUploadStatus)
            val tvProgress =
                    binding.root.findViewById<android.widget.TextView>(R.id.tvUploadProgress)
            val btnRetry =
                    binding.root.findViewById<com.google.android.material.button.MaterialButton>(
                            R.id.btnRetryUpload
                    )

            when (state.status) {
                UploadStateManager.UploadStatus.IDLE -> {
                    progressCard?.visibility = View.GONE
                }
                UploadStateManager.UploadStatus.COMPRESSING,
                UploadStateManager.UploadStatus.UPLOADING -> {
                    progressCard?.visibility = View.VISIBLE
                    progressBar?.visibility = View.VISIBLE
                    btnRetry?.visibility = View.GONE
                    progressBar?.progress = state.progress
                    tvStatus?.text = state.currentOperation
                    tvProgress?.text = "${state.progress}%"
                    tvStatus?.setTextColor(ContextCompat.getColor(this, android.R.color.black))
                }
                UploadStateManager.UploadStatus.COMPLETE -> {
                    progressCard?.visibility = View.VISIBLE
                    progressBar?.visibility = View.VISIBLE
                    btnRetry?.visibility = View.GONE
                    progressBar?.progress = 100
                    tvStatus?.text = "Upload complete!"
                    tvProgress?.text = "100%"
                    // Hide after 2 seconds
                    progressCard?.postDelayed(
                            {
                                progressCard.visibility = View.GONE
                                UploadStateManager.reset()
                            },
                            2000
                    )
                }
                UploadStateManager.UploadStatus.ERROR -> {
                    progressCard?.visibility = View.VISIBLE
                    progressBar?.visibility = View.GONE
                    btnRetry?.visibility = View.VISIBLE
                    tvStatus?.text = state.errorMessage ?: "Upload failed"
                    tvProgress?.text = "Error"
                    tvStatus?.setTextColor(
                            ContextCompat.getColor(this, android.R.color.holo_red_dark)
                    )

                    // Retry button click handler
                    btnRetry?.setOnClickListener {
                        // Reset upload state
                        UploadStateManager.reset()
                        progressCard?.visibility = View.GONE

                        // Navigate to create post screen so user can retry
                        try {
                            navigateTo(Destination.CreatePostFragment)
                        } catch (e: Exception) {
                            // If navigation fails, just show toast
                            Toast.makeText(
                                            this,
                                            "Please go to Create Post and try again",
                                            Toast.LENGTH_LONG
                                    )
                                    .show()
                        }
                    }

                    // Auto-hide after 10 seconds if user doesn't interact
                    progressCard?.postDelayed(
                            {
                                if (UploadStateManager.hasError()) {
                                    progressCard.visibility = View.GONE
                                    UploadStateManager.reset()
                                }
                            },
                            10000
                    )
                }
            }
        }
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
                            appUpdateInfo.updateAvailability() ==
                                    UpdateAvailability.UPDATE_AVAILABLE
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
                    // Do NOT close the app here to avoid unwanted exits on devices with Play
                    // issues.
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
                    Log.e(
                            "MainActivity",
                            "In-app update failed or returned unexpected resultCode=$resultCode"
                    )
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
            val heightAnimator =
                    ValueAnimator.ofInt(0, targetHeight).apply {
                        duration = 300
                        interpolator = AccelerateDecelerateInterpolator()
                        addUpdateListener { animator ->
                            card.layoutParams.height = animator.animatedValue as Int
                            card.requestLayout()
                        }
                    }
            val alphaAnimator =
                    ValueAnimator.ofFloat(0f, 1f).apply {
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
        val animator =
                ValueAnimator.ofInt(initialHeight, 0).apply {
                    duration = 300
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { valueAnimator ->
                        card.layoutParams.height = valueAnimator.animatedValue as Int
                        card.requestLayout()
                    }
                    addListener(
                            object : AnimatorListenerAdapter() {
                                override fun onAnimationEnd(animation: android.animation.Animator) {
                                    card.visibility = View.INVISIBLE
                                    card.alpha = 1f
                                }
                            }
                    )
                }
        animator.start()
    }

    private fun openDrawer() {
        binding.drawerLayoutMain.openDrawer(GravityCompat.START)
    }

    private fun handleMenuItemClick(menuItem: MenuItem) {
        when (menuItem.itemId) {
            R.id.item_menu_profile -> navigateTo(Destination.ProfileFragment)
            R.id.item_menu_settings -> navigateTo(Destination.SettingsFragment)
            R.id.customerOrdersFragment -> navigateTo(Destination.CustomerOrders)
            R.id.item_menu_visitor -> navigateTo(Destination.VisitorsFragment)
            R.id.item_menu_events -> navigateTo(Destination.AttendingEventsFragment)
            R.id.item_menu_facilities -> navigateTo(Destination.BookedFacilitiesFragment)
            R.id.menu_logout -> {
                // Reset menu state on logout
                menuItemsSetup = false
                currentRole = null
                Log.d("MainActivity", "Logout: Reset menu state")
                getFirebaseAuth()?.signOut()
                navigateTo(Destination.LoginFragment)
            }
            else -> Toast.makeText(this, "Unknown Item", Toast.LENGTH_SHORT).show()
        }
        binding.drawerLayoutMain.closeDrawer(GravityCompat.START)
    }

    // Using NavController with NavOptions to add fade animations during navigation.
    override fun navigateTo(destination: Destination, sharedElements: Map<View, String>?) {
        // Create fade in/out animations; ensure you have fade_in.xml and fade_out.xml in res/anim
        // folder.
        val navOptions =
                NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setRestoreState(true)
                        .setEnterAnim(R.anim.fade_in)
                        .setExitAnim(R.anim.fade_out)
                        .setPopEnterAnim(R.anim.fragment_pop_enter)
                        .setPopExitAnim(R.anim.fade_out)
                        .build()

        val navOptionsClearBackStack =
                NavOptions.Builder()
                        .setPopUpTo(R.id.nav_graph, true)
                        .setLaunchSingleTop(true)
                        .setRestoreState(true)
                        .setEnterAnim(R.anim.fade_in)
                        .setExitAnim(R.anim.fade_out)
                        .setPopEnterAnim(R.anim.fragment_pop_enter)
                        .setPopExitAnim(R.anim.fade_out)
                        .build()

        val navOptionsSlide =
                NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setRestoreState(true)
                        .setEnterAnim(R.anim.slide_in_right)
                        .setExitAnim(R.anim.slide_out_right)
                        .setPopEnterAnim(
                                R.anim.fragment_pop_enter
                        ) // No animation for the incoming fragment when popping.
                        .setPopExitAnim(
                                R.anim.fragment_pop_exit
                        ) // Current fragment slides to right on pop.
                        .build()

        val navOptionsNoAnimation =
                NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setRestoreState(true)
                        .setEnterAnim(R.anim.no_animation)
                        .setExitAnim(R.anim.no_animation)
                        .setPopEnterAnim(
                                R.anim.no_animation
                        ) // No animation for the incoming fragment when popping.
                        .setPopExitAnim(
                                R.anim.no_animation
                        ) // Current fragment slides to right on pop.
                        .build()

        when (destination) {
            Destination.LoginFragment ->
                    navController.navigate(
                            R.id.action_global_loginFragment,
                            null,
                            navOptionsClearBackStack
                    )
            is Destination.RegisterFragment -> {
                val bundle = bundleOf("role" to destination.role)
                navController.navigate(R.id.action_global_registerFragment, bundle, navOptions)
            }
            Destination.AccountSetupFragment ->
                    navController.navigate(
                            R.id.action_global_accountSetupFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.AccountUpdateFragment ->
                    navController.navigate(
                            R.id.action_global_accountUpdateFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.AccountApprovalFragment ->
                    navController.navigate(
                            R.id.action_global_accountApprovalFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.SocialFeedFragment ->
                    navController.navigate(
                            R.id.action_global_socialFeedFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.CommunityFragment ->
                    navController.navigate(R.id.action_global_communityFragment, null, navOptions)
            Destination.LocalShops -> {
                // Navigate to LocalShopsFragment (which will handle role-based content)
                // Check authentication first
                val currentUser = getFirebaseAuth()?.currentUser
                val isUserVerified = SharedPrefManager.isUserVerified()
                val isProfileCreated = SharedPrefManager.isProfileCreated()

                if (currentUser == null || !isProfileCreated) {
                    // Not logged in or profile not created - redirect to login
                    binding.loadingContainer.visibility = View.GONE
                    navController.navigate(
                            R.id.action_global_loginFragment,
                            null,
                            navOptionsClearBackStack
                    )
                } else if (!isUserVerified) {
                    // User not verified - redirect to approval screen
                    binding.loadingContainer.visibility = View.GONE
                    navController.navigate(
                            R.id.action_global_accountApprovalFragment,
                            null,
                            navOptionsClearBackStack
                    )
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
                // Check if user is shop owner - if yes, go directly to shop list, otherwise show
                // categories
                checkUserRoleAndNavigate("City")
            }
            is Destination.ShopCategories -> {
                val bundle = bundleOf("filterType" to destination.filterType)
                navController.navigate(
                        R.id.action_global_shopCategoriesFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            is Destination.ExploreShops -> {
                val bundle =
                        bundleOf(
                                "filterType" to destination.filterType,
                                "category" to destination.category
                        )
                navController.navigate(
                        R.id.action_global_exploreShopsFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            Destination.BillsFragment ->
                    navController.navigate(R.id.action_global_billsFragment, null, navOptions)
            Destination.BookingsFragment ->
                    navController.navigate(
                            R.id.action_global_bookingsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.PollsFragment ->
                    navController.navigate(R.id.action_global_pollsFragment, null, navOptionsSlide)
            Destination.EventDetailsFragment ->
                    navController.navigate(
                            R.id.action_global_eventDetailsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.SettingsFragment ->
                    navController.navigate(
                            R.id.action_global_settingsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.PayBillsFragment ->
                    navController.navigate(
                            R.id.action_global_payBillsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.NotificationsFragment ->
                    navController.navigate(
                            R.id.action_global_notificationsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.VisitorsFragment ->
                    navController.navigate(
                            R.id.action_global_visitorsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.BookedFacilitiesFragment ->
                    navController.navigate(
                            R.id.action_global_bookedFacilitiesFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.AttendingEventsFragment ->
                    navController.navigate(
                            R.id.action_global_attendingEventsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.PostDetailsFragment ->
                    navController.navigate(
                            R.id.action_global_postDetailsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.SearchResultFragment ->
                    navController.navigate(
                            R.id.action_global_searchResultFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.HelpDeskFragment ->
                    navController.navigate(
                            R.id.action_global_helpDeskFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.DailyHelpFragment ->
                    navController.navigate(
                            R.id.action_global_dailyHelpFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.EmergencyNumbersFragment ->
                    navController.navigate(
                            R.id.action_global_emergencyNumbersFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.LocalDirectoryFragment ->
                    navController.navigate(
                            R.id.action_global_localDirectoryFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.SocietyResidentsFragment ->
                    navController.navigate(
                            R.id.action_global_societyResidentsFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.VehiclesParkedFragment ->
                    navController.navigate(
                            R.id.action_global_vehiclesParkedFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.NewPostFragment ->
                    navController.navigate(
                            R.id.action_global_newPostFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.CreatePostFragment ->
                    navController.navigate(
                            R.id.action_global_createPostFragment,
                            null,
                            navOptionsSlide
                    )
            is Destination.PostDetailFragment -> {
                val bundle = bundleOf("postId" to destination.postId)
                navController.navigate(
                        R.id.action_global_socialPostDetailsFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            is Destination.CreateShopFragment -> {
                val bundle = bundleOf("shopType" to destination.shopType)
                navController.navigate(
                        R.id.action_global_createShopFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            Destination.MyShopOwner ->
                    navController.navigate(
                            R.id.action_global_shopDetailsOwnerFragment,
                            null,
                            navOptionsSlide
                    )
            is Destination.ShopOrders -> {
                val bundle = bundleOf("shopId" to destination.shopId)
                navController.navigate(
                        R.id.action_global_shopOrdersFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            is Destination.ShopOrderDetails -> {
                val bundle =
                        bundleOf("shopId" to destination.shopId, "orderId" to destination.orderId)
                navController.navigate(
                        R.id.action_global_shopOrderDetailsFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            Destination.CustomerOrders ->
                    navController.navigate(
                            R.id.action_global_customerOrdersFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.Cart ->
                    navController.navigate(R.id.action_global_cartFragment, null, navOptionsSlide)
            Destination.EditShop ->
                    navController.navigate(R.id.editShopFragment, null, navOptionsSlide)
            is Destination.AddEditProduct -> {
                val bundle =
                        bundleOf(
                                "shopId" to destination.shopId,
                                "productId" to destination.productId
                        )
                navController.navigate(
                        R.id.action_global_addEditProductFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            is Destination.ProductList -> {
                val bundle = bundleOf("shopId" to destination.shopId)
                navController.navigate(
                        R.id.action_global_productListFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            is Destination.ProductDetails -> {
                val bundle =
                        bundleOf(
                                "shopId" to destination.shopId,
                                "productId" to destination.productId
                        )
                navController.navigate(
                        R.id.action_global_productDetailsFragment,
                        bundle,
                        navOptionsSlide
                )
            }
            Destination.RequestFoodFragment ->
                    navController.navigate(
                            R.id.action_global_requestFoodFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.ProfileFragment ->
                    navController.navigate(
                            R.id.action_global_profileFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.HomemakerHomeFragment ->
                    navController.navigate(
                            R.id.action_global_homemakerHomeFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.DeliveryPartnerHomeFragment ->
                    navController.navigate(
                            R.id.action_global_deliveryPartnerHomeFragment,
                            null,
                            navOptionsClearBackStack
                    )
            Destination.MessMenuFragment ->
                    navController.navigate(
                            R.id.action_global_messMenuFragment,
                            null,
                            navOptionsSlide
                    )
            Destination.SubscriptionFragment ->
                    navController.navigate(
                            R.id.action_global_subscriptionFragment,
                            null,
                            navOptionsSlide
                    )
            else -> {}
        }
    }

    private fun checkUserRoleAndNavigate(filterType: String) {
        val uid = getFirebaseAuth()?.currentUser?.uid

        // Create nav options for tab navigation
        val navOptionsForTab =
                NavOptions.Builder()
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
            navController.navigate(
                    R.id.action_global_shopCategoriesFragment,
                    bundle,
                    navOptionsForTab
            )
            return
        }

        val databaseRef = getFirebaseDatabase()?.getReference("users")?.child(uid)
        if (databaseRef == null) {
            Log.w("MainActivity", "Firebase Database not available for checkUserRoleAndNavigate")
            return
        }
        databaseRef
                .get()
                .addOnSuccessListener { snapshot ->
                    val roleRaw = (snapshot.child("role").value as? String) ?: ""
                    val statusRaw = (snapshot.child("status").value as? String) ?: ""
                    val role = roleRaw.trim().lowercase()
                    val status = statusRaw.trim()

                    val isApprovedShopOwner =
                            (role == "shop_owner" && status.equals("Approved", ignoreCase = true))

                    if (isApprovedShopOwner) {
                        // Shop owner: Navigate directly to shop list (no category filter, shows all
                        // shops)
                        val bundle =
                                bundleOf(
                                        "filterType" to filterType,
                                        "category" to "" // Empty category means show all shops
                                )
                        navController.navigate(
                                R.id.action_global_exploreShopsFragment,
                                bundle,
                                navOptionsForTab
                        )
                    } else {
                        // Regular user or tenant: Show category grid first
                        val bundle = bundleOf("filterType" to filterType)
                        navController.navigate(
                                R.id.action_global_shopCategoriesFragment,
                                bundle,
                                navOptionsForTab
                        )
                    }
                }
                .addOnFailureListener {
                    // On error, default to category grid
                    val bundle = bundleOf("filterType" to filterType)
                    navController.navigate(
                            R.id.action_global_shopCategoriesFragment,
                            bundle,
                            navOptionsForTab
                    )
                }
    }

    private fun verifyUserStatusAndNavigate(uid: String) {
        // CRITICAL: Reset menu state when a new user logs in
        // This ensures the menu is properly updated for the new user's role
        menuItemsSetup = false
        currentRole = null
        Log.d("MainActivity", "verifyUserStatusAndNavigate: Reset menu state for new user login")

        val databaseRef = getFirebaseDatabase()?.getReference("users")?.child(uid)
        if (databaseRef == null) {
            Log.w("MainActivity", "Firebase Database not available for verifyUserStatusAndNavigate")
            return
        }
        databaseRef
                .get()
                .addOnSuccessListener { dataSnapshot ->
                    if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {
                        val statusRaw = (dataSnapshot.child("status").value as? String) ?: ""
                        val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                        val roleResolution = RoleRouter.resolve(roleRaw, statusRaw)
                        val role = roleResolution.roleLower
                        val sharedPref = getSharedPreferences("pref", Context.MODE_PRIVATE)

                        // Load and save all user data to SharedPreferences
                        val societyId = dataSnapshot.child("societyId").value?.toString() ?: ""
                        SharedPrefManager.putString("societyId", societyId)
                        SharedPrefManager.putString(
                                "userName",
                                dataSnapshot.child("name").value?.toString() ?: ""
                        )
                        SharedPrefManager.putString(
                                "userId",
                                uid
                        ) // Save userId for FCM token management
                        val societyNameValue =
                                (dataSnapshot.child("societyName").value as? String) ?: ""
                        if (societyNameValue.isNotEmpty()) {
                            SharedPrefManager.putString("societyName", societyNameValue)
                        }
                        SharedPrefManager.putString(
                                "flatDetails",
                                (dataSnapshot.child("block").value?.toString()
                                        ?: "") +
                                        " ${dataSnapshot.child("apartment_no").value?.toString() ?: ""}"
                        )
                        SharedPrefManager.putString(
                                "contactNo",
                                dataSnapshot.child("contact_no").value?.toString() ?: ""
                        )

                        // Update local variables
                        userName = SharedPrefManager.getString("userName")
                        societyName = SharedPrefManager.getString("societyName")
                        flatDetails = SharedPrefManager.getString("flatDetails")
                        contactNo = SharedPrefManager.getString("contactNo")

                        // Update app bar UI with loaded data
                        binding.textViewName.text = userName
                        binding.textView18.text = "$societyName $flatDetails"
                        binding.textView19.text = contactNo

                        // Tenant, Owner, and Chef roles can login without approval, others need
                        // "Approved" status
                        val canLogin = roleResolution.canLogin

                        if (canLogin) {
                            // User can login - update SharedPreferences and navigate appropriately
                            SharedPrefManager.putBoolean(
                                    SharedPrefManager.KEY_IS_USER_VERIFIED,
                                    true
                            )
                            SharedPrefManager.putBoolean(
                                    SharedPrefManager.KEY_IS_PROFILE_CREATED,
                                    true
                            )

                            // CRITICAL: Register for FCM notifications and save token
                            if (societyId.isNotEmpty() && uid.isNotEmpty()) {
                                notificationScope.launch {
                                    try {
                                        // Subscribe to society topic
                                        FCMTokenManager.subscribeToSocietyTopic(societyId)

                                        // Generate and save FCM token
                                        val token =
                                                FCMTokenManager.generateAndSaveToken(societyId, uid)
                                        if (token != null) {
                                            Log.d(
                                                    "MainActivity",
                                                    "✅ FCM token registered successfully for user: $uid"
                                            )
                                        } else {
                                            Log.e(
                                                    "MainActivity",
                                                    "❌ Failed to register FCM token for user: $uid"
                                            )
                                        }
                                    } catch (e: Exception) {
                                        Log.e("MainActivity", "❌ Error registering FCM token", e)
                                    }
                                }
                            } else {
                                Log.w(
                                        "MainActivity",
                                        "⚠️ Cannot register FCM token: societyId or userId is empty"
                                )
                            }

                            // Update current role
                            currentRole = role

                            // NOTE: Chef-specific dashboard is currently disabled in the user app.
                            // Even if a user has role == "chef", we keep them in the regular tenant
                            // flow.
                            // Update bottom navigation AFTER data is loaded and UI is updated
                            // This will set up menu items visibility (Home, My Orders) based on
                            // role and society
                            // Pass the role to setupBottomNavigationForSociety so it can set orders
                            // visibility immediately
                            // IMPORTANT: Set up menu items BEFORE showing UI to ensure visibility
                            // is correct
                            setupBottomNavigationForSociety(role)

                            // Note: showMainUI() is now called only for regular users in the
                            // navigation logic below
                            // to prevent UI flash for homemakers/delivery partners

                            // CRITICAL: Enforce menu item visibility AFTER UI is shown using post()
                            // This ensures the visibility is applied when the bottom navigation is
                            // actually visible
                            // This is essential for first-time login to work correctly
                            binding.bottomNavigationView.post {
                                val subMenuItem =
                                        binding.bottomNavigationView.menu.findItem(
                                                R.id.messMenuFragment
                                        )
                                if (subMenuItem != null) {
                                    val roleLower = role.trim().lowercase()
                                    val shouldShowSub =
                                            when (roleLower) {
                                                "tenant", "admin", "owner" -> true
                                                "shop_owner" -> false
                                                else -> false
                                            }
                                    // Always enforce the correct visibility based on role - this is
                                    // the source of truth
                                    subMenuItem.isVisible = shouldShowSub
                                    Log.d(
                                            "MainActivity",
                                            "Mess Subscription menu item visibility enforced in post() after UI shown: $shouldShowSub (role: $roleLower)"
                                    )
                                }
                            }

                            // Reset loading flag
                            isDataLoading = false

                            // Check for pending deep link
                            // Check for pending deep link post
                            val pendingPostId =
                                    SharedPrefManager.getString("pending_deeplink_postId", "")
                            if (pendingPostId.isNotEmpty()) {
                                // Clear the pending deep link
                                SharedPrefManager.remove("pending_deeplink_postId")
                                // Navigate to the post
                                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                                !isFinishing &&
                                                !isDestroyed
                                ) {
                                    navigateTo(Destination.PostDetailFragment(pendingPostId))
                                }
                                return@addOnSuccessListener
                            }

                            // Check for pending notification post
                            val pendingNotificationPostId =
                                    SharedPrefManager.getString("pending_notification_postId", "")
                            if (pendingNotificationPostId.isNotEmpty()) {
                                // Clear the pending notification
                                SharedPrefManager.remove("pending_notification_postId")
                                // Navigate to the post
                                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                                !isFinishing &&
                                                !isDestroyed
                                ) {
                                    navigateTo(
                                            Destination.PostDetailFragment(
                                                    pendingNotificationPostId
                                            )
                                    )
                                }
                                return@addOnSuccessListener
                            }

                            // No pending navigation, proceed with normal flow
                            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                            !isFinishing &&
                                            !isDestroyed
                            ) {
                                when (role) {
                                    "homemaker" -> {
                                        isDataLoading = false
                                        navigateTo(Destination.HomemakerHomeFragment)
                                    }
                                    "delivery_partner" -> {
                                        isDataLoading = false
                                        navigateTo(Destination.DeliveryPartnerHomeFragment)
                                    }
                                    else -> {
                                        // For regular users, setup UI and navigate
                                        // Important: showMainUI() hides loading and shows app
                                        // bar/bottom nav
                                        showMainUI()
                                        navController.navigate(
                                                R.id.action_global_localShopsFragment,
                                                null,
                                                navOptions
                                        )
                                        isDataLoading = false
                                    }
                                }
                            } else {
                                isDataLoading = false
                                Log.w(
                                        "MainActivity",
                                        "Skipping navigation; activity not in a valid state"
                                )
                            }
                        } else {
                            // User is not approved - ensure SharedPreferences reflects this and
                            // navigate to approval screen
                            val editor = sharedPref.edit()
                            editor.putBoolean("isUserVerified", false)
                            editor.putBoolean("isProfileCreated", true)
                            editor.apply()

                            // Update bottom navigation even for unapproved users (in case they get
                            // approved)
                            // This will set up menu items visibility (Home, My Orders) based on
                            // role and society
                            // Pass the role to set orders visibility immediately
                            setupBottomNavigationForSociety(role)

                            // Show app bar and bottom navigation, hide loading
                            // Note: setupOrdersMenuItemVisibility is called inside
                            // setupBottomNavigationForSociety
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
                }
                .addOnFailureListener { exception ->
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
                        // This will set up menu items visibility (Home, My Orders) based on role
                        // and society
                        setupBottomNavigationForSociety()
                        // Show app bar and bottom navigation, hide loading
                        // Note: setupOrdersMenuItemVisibility is called inside
                        // setupBottomNavigationForSociety
                        showMainUI()
                    } else {
                        // No data available - hide loading
                        binding.loadingContainer.visibility = View.GONE
                    }

                    if (isUserVerified) {
                        // Navigate directly to fragment to avoid loop
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                        !isFinishing &&
                                        !isDestroyed
                        ) {
                            navController.navigate(
                                    R.id.action_global_localShopsFragment,
                                    null,
                                    navOptions
                            )
                        } else {
                            Log.w(
                                    "MainActivity",
                                    "Skipping navigation to LocalShopsFragment in error handler; activity not in a valid state"
                            )
                        }
                    } else if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) &&
                                    !isFinishing &&
                                    !isDestroyed
                    ) {
                        navigateTo(Destination.AccountApprovalFragment)
                    } else {
                        Log.w(
                                "MainActivity",
                                "Skipping navigation to AccountApprovalFragment in error handler; activity not in a valid state"
                        )
                    }
                }
    }

    private fun showMainUI() {
        // Hide loading container
        binding.loadingContainer.visibility = View.GONE
        // Show app bar and bottom navigation
        binding.cardView.visibility = View.VISIBLE
        binding.bottomNavigationView.visibility = View.VISIBLE
        // Note: Menu items visibility should already be set correctly by
        // setupBottomNavigationForSociety()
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
            Log.d(
                    "MainActivity",
                    "setupBottomNavigationForSociety: Already set up with role=$currentRole, skipping (new role=$roleLower)"
            )
            return
        }

        // Update current role if provided
        if (role != null) {
            val previousRole = currentRole
            currentRole = roleLower
            if (previousRole != null && previousRole != roleLower) {
                Log.d(
                        "MainActivity",
                        "setupBottomNavigationForSociety: Role changed from $previousRole to $roleLower - updating menu"
                )
                // Force menu update when role changes
                menuItemsSetup = false
            } else if (previousRole == null) {
                Log.d(
                        "MainActivity",
                        "setupBottomNavigationForSociety: Setting up menu with role=$roleLower (initial setup)"
                )
            }
        }

        val isShopOwner = roleLower == "shop_owner"

        Log.d(
                "MainActivity",
                "setupBottomNavigationForSociety: isShopOwner=$isShopOwner, roleLower=$roleLower, menuItemsSetup=$menuItemsSetup"
        )

        // Switch menu based on role
        // CRITICAL: Always clear and re-inflate to ensure clean menu state
        binding.bottomNavigationView.menu.clear()

        if (isShopOwner) {
            // Shop owner menu: Home, Society Shop, City Shop, My Shop Orders
            binding.bottomNavigationView.inflateMenu(R.menu.menu_bottom_shop_owner)
            Log.d("MainActivity", "✓ Switched to SHOP OWNER menu (menu_bottom_shop_owner.xml)")

            // Verify menu item exists
            val shopOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.shopOrdersMenuItem)
            val customerOrdersItem =
                    binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)

            if (shopOrdersItem != null) {
                shopOrdersItem.isEnabled = true
                shopOrdersItem.isVisible = true
                Log.d("MainActivity", "✓ Shop Orders menu item found and visible")
            } else {
                Log.e("MainActivity", "✗ ERROR: Shop Orders menu item NOT FOUND in menu!")
            }

            // Ensure customer orders item is NOT in shop owner menu
            if (customerOrdersItem != null) {
                Log.e(
                        "MainActivity",
                        "✗ ERROR: Customer Orders item found in shop owner menu - should not be here!"
                )
            }
        } else {
            // Regular user menu: Home, Society Shop, City Shop, My Orders
            binding.bottomNavigationView.inflateMenu(R.menu.menu_bottom)
            Log.d("MainActivity", "✓ Switched to REGULAR USER menu (menu_bottom.xml)")

            // Verify menu item exists
            val customerOrdersItem =
                    binding.bottomNavigationView.menu.findItem(R.id.customerOrdersFragment)
            val shopOrdersItem = binding.bottomNavigationView.menu.findItem(R.id.shopOrdersMenuItem)

            if (customerOrdersItem != null) {
                Log.d("MainActivity", "✓ Customer Orders menu item found")
            } else {
                Log.e("MainActivity", "✗ ERROR: Customer Orders menu item NOT FOUND in menu!")
            }

            // Ensure shop orders item is NOT in regular user menu
            if (shopOrdersItem != null) {
                Log.e(
                        "MainActivity",
                        "✗ ERROR: Shop Orders item found in regular user menu - should not be here!"
                )
            }
        }

        // Hide Home fragment menu item for "Candeur 40" society users
        val societyName = SharedPrefManager.getString("societyName")
        val isCandeur40 = societyName.equals("Candeur 40", ignoreCase = true)

        Log.d(
                "MainActivity",
                "setupBottomNavigationForSociety: societyName='$societyName', isCandeur40=$isCandeur40, role=$roleLower"
        )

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
        val requestFoodMenuItem =
                binding.bottomNavigationView.menu.findItem(R.id.requestFoodFragment)
        if (requestFoodMenuItem != null) {
            // Hide Request Food for now as chef-related features are disabled in the user app
            requestFoodMenuItem.isVisible = false
            Log.d("MainActivity", "Request Food menu item hidden (chef features disabled)")
        }

        // For regular users, setup "Mess Subscription" menu item visibility
        // Shop owners don't have this menu item
        if (!isShopOwner) {
            // Setup "Mess Subscription" menu item visibility based on user role
            // If role is provided, set it immediately (synchronous), otherwise fetch async
            if (role != null) {
                setupSubscriptionMenuItemVisibility(role)
            } else {
                setupSubscriptionMenuItemVisibility()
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
        val subscriptionMenuItem = binding.bottomNavigationView.menu.findItem(R.id.messMenuFragment)
        subscriptionMenuItem?.isVisible = false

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
        // If society name is not loaded yet, setupBottomNavigationForSociety will handle it after
        // data loads

        // Also check if we can determine user role immediately from SharedPreferences or Firebase
        // This helps for shop owners to hide "My Orders" immediately
        val currentUser = getFirebaseAuth()?.currentUser
        if (currentUser != null) {
            // Try to get role from the data we already have in verifyUserStatusAndNavigate
            // If not available, setupOrdersMenuItemVisibility will handle it async
        }
    }

    private fun setupSubscriptionMenuItemVisibility(role: String? = null) {
        val subscriptionMenuItem = binding.bottomNavigationView.menu.findItem(R.id.messMenuFragment)
        if (subscriptionMenuItem == null) {
            Log.w("MainActivity", "Subscription menu item not found in bottom navigation")
            menuItemsSetup = true // Mark as set up even if menu item not found
            return
        }

        // If role is provided, set visibility immediately (synchronous)
        if (role != null) {
            val roleLower = role.trim().lowercase()
            val shouldShowSubscription =
                    when (roleLower) {
                        "tenant", "admin", "owner" -> true
                        "shop_owner" -> false
                        else -> false
                    }

            // CRITICAL: Set visibility based on role - this is the single source of truth
            subscriptionMenuItem.isVisible = shouldShowSubscription
            menuItemsSetup = true

            Log.d(
                    "MainActivity",
                    "Subscription menu item visibility (sync): $shouldShowSubscription (role: $roleLower)"
            )

            // Use post() to ensure visibility is applied after the view is laid out
            // This is critical when bottom nav might not be visible yet
            binding.bottomNavigationView.post {
                // Re-apply visibility to ensure it's set correctly after view is visible
                val menuItem = binding.bottomNavigationView.menu.findItem(R.id.messMenuFragment)
                if (menuItem != null) {
                    menuItem.isVisible = shouldShowSubscription
                    Log.d(
                            "MainActivity",
                            "Subscription menu item visibility re-applied in post(): $shouldShowSubscription (role: $roleLower)"
                    )
                }
            }

            return
        }

        // Hide immediately before async call
        subscriptionMenuItem.isVisible = false

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            subscriptionMenuItem.isVisible = false
            menuItemsSetup = true // Mark as set up
            return
        }

        val databaseRef =
                FirebaseDatabase.getInstance().getReference("users").child(currentUser.uid)
        databaseRef
                .get()
                .addOnSuccessListener { dataSnapshot ->
                    if (dataSnapshot.exists()) {
                        val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                        val role = roleRaw.trim().lowercase()

                        // CRITICAL: If role is shop_owner, we need to switch to shop owner menu
                        // This ensures the correct menu is displayed when role is fetched
                        // asynchronously
                        if (role == "shop_owner") {
                            Log.d(
                                    "MainActivity",
                                    "Role fetched async: shop_owner - switching to shop owner menu"
                            )
                            setupBottomNavigationForSociety(role)
                            return@addOnSuccessListener
                        }

                        // Show "Mess Subscription" for tenant, admin, and owner roles
                        // Hide it for shop_owner role
                        val shouldShowSubscription =
                                when (role) {
                                    "tenant", "admin", "owner" -> true
                                    "shop_owner" -> false
                                    else -> false
                                }

                        subscriptionMenuItem.isVisible = shouldShowSubscription
                        menuItemsSetup = true // Mark as set up after async call completes
                        currentRole = role // Update current role
                        Log.d(
                                "MainActivity",
                                "Subscription menu item visibility (async): $shouldShowSubscription (role: $role)"
                        )
                    } else {
                        subscriptionMenuItem.isVisible = false
                        menuItemsSetup = true // Mark as set up
                    }
                }
                .addOnFailureListener {
                    Log.e(
                            "MainActivity",
                            "Failed to check user role for subscription menu visibility"
                    )
                    subscriptionMenuItem.isVisible = false
                    menuItemsSetup = true // Mark as set up even on failure
                }
    }

    private fun checkUserProfile(uid: String) {
        val databaseRef = getFirebaseDatabase()?.getReference("users")?.child(uid)
        if (databaseRef == null) {
            Log.w("MainActivity", "Firebase Database not available for checkUserProfile")
            return
        }
        databaseRef
                .get()
                .addOnSuccessListener { dataSnapshot ->
                    if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {

                        SharedPrefManager.putString(
                                "societyId",
                                dataSnapshot.child("societyId").value.toString()
                        )
                        SharedPrefManager.putString(
                                "userName",
                                dataSnapshot.child("name").value.toString()
                        )
                        SharedPrefManager.putString(
                                "societyName",
                                dataSnapshot.child("societyName").value.toString()
                        )
                        SharedPrefManager.putString(
                                "flatDetails",
                                dataSnapshot.child("block").value.toString() +
                                        " ${dataSnapshot.child("apartment_no").value.toString()}"
                        )
                        SharedPrefManager.putString(
                                "contactNo",
                                dataSnapshot.child("contact_no").value.toString()
                        )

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
                        // This will set up menu items visibility (Home, My Orders) based on role
                        // and society
                        // Pass the role to set orders visibility immediately
                        setupBottomNavigationForSociety(role)

                        // Show app bar and bottom navigation, hide loading
                        // Note: setupOrdersMenuItemVisibility is called inside
                        // setupBottomNavigationForSociety
                        showMainUI()
                    } else {
                        Log.d(
                                "TAG",
                                "checkUserProfile: Name does not exist, navigating to AccountSetupFragment"
                        )
                        // Hide loading container if profile doesn't exist
                        binding.loadingContainer.visibility = View.GONE
                    }
                }
                .addOnFailureListener { exception ->
                    Log.e("TAG", "checkUserProfile: Failed to retrieve data", exception)
                    // Hide loading container on error
                    binding.loadingContainer.visibility = View.GONE

                    // #region agent log
                    try {
                        val logFile =
                                java.io.File(
                                        "c:\\Users\\Chaitany Kakde\\StudioProjects\\Livein_User\\.cursor\\debug.log"
                                )
                        val json =
                                """{"sessionId":"debug-session","runId":"run4","hypothesisId":"FINAL_FIX","location":"MainActivity.kt:1276","message":"Using Toast instead of Snackbar to avoid FragmentContainerView issue","data":{"reason":"Snackbar's addToTargetParent finds FragmentContainerView which rejects non-Fragment views"},"timestamp":${System.currentTimeMillis()}}"""
                        logFile.appendText(json + "\n")
                    } catch (e: Exception) {
                        /* ignore */
                    }
                    // #endregion

                    // FINAL FIX: Use Toast instead of Snackbar
                    // Root Cause: Snackbar's addToTargetParent() method searches the view hierarchy
                    // to find a parent.
                    // It finds FragmentContainerView (nav_host_fragment) which has a restriction:
                    // it only allows
                    // views that are associated with Fragments. Snackbar's view is NOT a Fragment,
                    // so it gets rejected.
                    // Solution: Use Toast which doesn't attach to the view hierarchy - it uses
                    // WindowManager directly.
                    Toast.makeText(
                                    this,
                                    "Error: Unable to verify profile information.",
                                    Toast.LENGTH_SHORT
                            )
                            .show()
                }
    }

    /**
     * Handle deep link navigation for social media posts
     * @return true if deep link was handled, false otherwise
     */
    private fun handleDeepLink(intent: android.content.Intent?): Boolean {
        val data = intent?.data ?: return false
        val scheme = data.scheme
        val host = data.host

        // Handle livein://post/{societyId}/{postId}
        if (scheme == "livein" && host == "post") {
            val pathSegments = data.pathSegments
            if (pathSegments.size >= 2) {
                val societyId = pathSegments[0]
                val postId = pathSegments[1]

                Log.d("MainActivity", "Deep link detected: societyId=$societyId, postId=$postId")

                // Wait for user data to load, then navigate
                if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                    // User is already logged in, navigate immediately
                    navigateTo(Destination.PostDetailFragment(postId))
                } else {
                    // Store the postId to navigate after login
                    SharedPrefManager.putString("pending_deeplink_postId", postId)

                    // After user data loads, check for pending deep link in
                    // verifyUserStatusAndNavigate
                }
                return true
            }
        }

        // Handle https://livein.app/post/{societyId}/{postId}
        if ((scheme == "https" || scheme == "http") && host?.contains("livein") == true) {
            val path = data.path
            if (path != null && path.startsWith("/post/")) {
                val segments = path.removePrefix("/post/").split("/")
                if (segments.size >= 2) {
                    val societyId = segments[0]
                    val postId = segments[1]

                    Log.d(
                            "MainActivity",
                            "HTTP deep link detected: societyId=$societyId, postId=$postId"
                    )

                    if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                        navigateTo(Destination.PostDetailFragment(postId))
                    } else {
                        SharedPrefManager.putString("pending_deeplink_postId", postId)
                    }
                    return true
                }
            }
        }

        return false
    }

    /** Handle navigation when app is opened from a notification */
    private fun handleNotificationNavigation(intent: android.content.Intent?) {
        // Check for post notification first
        val postId = intent?.getStringExtra("notification_postId")
        val notificationType = intent?.getStringExtra("notification_type")

        if (notificationType == "new_post" && postId != null) {
            Log.d("MainActivity", "Post notification clicked: postId=$postId")
            // Wait for user data to load, then navigate
            if (userName.isNotEmpty() && societyName.isNotEmpty()) {
                navigateTo(Destination.PostDetailFragment(postId))
            } else {
                // Store postId to navigate after login
                SharedPrefManager.putString("pending_notification_postId", postId)
            }
            return
        }

        // Handle order notifications
        val screen = intent?.getStringExtra("notification_screen")
        val shopId = intent?.getStringExtra("notification_shopId")

        when (val action = NotificationNavigator.resolve(screen, shopId)) {
            is NotificationNavigator.NotificationAction.Navigate -> navigateTo(action.destination)
            NotificationNavigator.NotificationAction.None -> Unit
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                    NotificationChannel(
                                    "announcements_channel",
                                    "Announcements",
                                    NotificationManager.IMPORTANCE_HIGH
                            )
                            .apply {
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
        setIntent(intent)
        // Handle deep link when app is already running
        if (!handleDeepLink(intent)) {
            // Handle notification navigation when app is already running
            handleNotificationNavigation(intent)
        }
    }

    private val requestPermissionLauncher =
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {
                    isGranted: Boolean ->
                if (isGranted) {
                    Log.d("MainActivity", "Notification permission granted")
                } else {
                    Log.d("MainActivity", "Notification permission denied")
                }
            }

    // Helper function to find FragmentContainerView in view hierarchy
    private fun findFragmentContainerView(view: View?): View? {
        if (view == null) return null
        if (view.javaClass.simpleName == "FragmentContainerView") {
            return view
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val child = findFragmentContainerView(view.getChildAt(i))
                if (child != null) return child
            }
        }
        return null
    }

    // Helper function to get view hierarchy as string
    private fun getViewHierarchy(view: View?, depth: Int, maxDepth: Int): String {
        if (view == null || depth > maxDepth) return ""
        val indent = "  ".repeat(depth)
        val className = view.javaClass.simpleName
        val viewId =
                if (view.id != View.NO_ID) {
                    try {
                        resources.getResourceEntryName(view.id)
                    } catch (e: Exception) {
                        String.format("0x%08X", view.id)
                    }
                } else {
                    "NO_ID"
                }
        var result = "$indent$className(id=$viewId)\n"
        if (view is ViewGroup && depth < maxDepth) {
            for (i in 0 until view.childCount) {
                result += getViewHierarchy(view.getChildAt(i), depth + 1, maxDepth)
            }
        }
        return result
    }
    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        paymentResultListener?.onPaymentSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        paymentResultListener?.onPaymentError(code, response, paymentData)
    }
}
