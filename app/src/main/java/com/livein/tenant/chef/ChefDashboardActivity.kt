package com.livein.tenant.chef

import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.MenuItem
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.core.view.GravityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.R
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.databinding.ActivityChefDashboardBinding
import com.livein.tenant.firebase.chef.ChefRequest
import com.livein.tenant.firebase.chef.ChefRequestRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ChefDashboardActivity : AppCompatActivity(), AppNavigator {

    private lateinit var binding: ActivityChefDashboardBinding
    private val repo = ChefRequestRepository()
    private val uiScope = CoroutineScope(Job() + Dispatchers.Main)

    private var pendingListener: ValueEventListener? = null
    private var activeListener: ValueEventListener? = null
    private var isExpanded = false
    private var targetHeight = 0
    private var currentTab = "new_orders" // Track current tab

    private val newOrdersAdapter = NewOrdersAdapter { request -> acceptRequest(request) }
    private val activeOrdersAdapter = ActiveOrdersAdapter { request -> markCompleted(request) }

    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChefDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Check if user is logged in
        if (auth.currentUser == null) {
            // Redirect to login
            finish()
            return
        }

        setupUI()
        setupDrawer()
        setupBottomNavigation()
        setupRecyclerViews()
        loadUserData()
        startListening()
    }

    private fun setupUI() {
        // Setup expandable card animation
        binding.cardExpandMoredetails.viewTreeObserver.addOnPreDrawListener(
                object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        binding.cardExpandMoredetails.viewTreeObserver.removeOnPreDrawListener(this)
                        targetHeight = binding.cardExpandMoredetails.height
                        binding.cardExpandMoredetails.layoutParams.height = 0
                        binding.cardExpandMoredetails.visibility = View.INVISIBLE
                        return true
                    }
                }
        )

        // Click on name to expand/collapse details
        binding.textViewName.setOnClickListener { toggleCard() }
    }

    private fun setupDrawer() {
        binding.sideNavigationView.setNavigationItemSelectedListener { menuItem ->
            handleMenuItemClick(menuItem)
            true
        }
        binding.imgSidemenu.setOnClickListener { openDrawer() }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.chefNewOrders -> {
                    switchToNewOrders()
                    true
                }
                R.id.chefMyOrders -> {
                    switchToMyOrders()
                    true
                }
                else -> false
            }
        }
        // Set initial selection
        binding.bottomNavigationView.selectedItemId = R.id.chefNewOrders
    }

    private fun switchToNewOrders() {
        currentTab = "new_orders"
        binding.rvNewOrders.visibility = View.VISIBLE
        binding.rvMyOrders.visibility = View.GONE
        binding.tvEmptyNewOrders.visibility = View.GONE
        binding.tvEmptyMyOrders.visibility = View.GONE
        // Show empty state if list is empty
        if (newOrdersAdapter.itemCount == 0) {
            binding.tvEmptyNewOrders.visibility = View.VISIBLE
        }
    }

    private fun switchToMyOrders() {
        currentTab = "my_orders"
        binding.rvNewOrders.visibility = View.GONE
        binding.rvMyOrders.visibility = View.VISIBLE
        binding.tvEmptyNewOrders.visibility = View.GONE
        binding.tvEmptyMyOrders.visibility = View.GONE
        // Show empty state if list is empty
        if (activeOrdersAdapter.itemCount == 0) {
            binding.tvEmptyMyOrders.visibility = View.VISIBLE
        }
    }

    private fun setupRecyclerViews() {
        binding.rvNewOrders.apply {
            layoutManager = LinearLayoutManager(this@ChefDashboardActivity)
            adapter = newOrdersAdapter
        }
        binding.rvMyOrders.apply {
            layoutManager = LinearLayoutManager(this@ChefDashboardActivity)
            adapter = activeOrdersAdapter
        }
    }

    private fun loadUserData() {
        val userName = SharedPrefManager.getString("userName")
        val societyName = SharedPrefManager.getString("societyName")
        val contactNo = SharedPrefManager.getString("contactNo")
        val flatDetails = SharedPrefManager.getString("flatDetails")

        // For chefs, flatDetails might be empty, so show kitchen name if available
        val user = auth.currentUser
        if (user != null) {
            FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(user.uid)
                    .child("kitchenName")
                    .get()
                    .addOnSuccessListener { snapshot ->
                        val kitchenName = snapshot.value as? String ?: ""
                        binding.textViewName.text = userName.ifEmpty { "Chef" }
                        val displayText =
                                if (kitchenName.isNotEmpty()) {
                                    "$societyName | $kitchenName"
                                } else if (flatDetails.isNotEmpty()) {
                                    "$societyName | $flatDetails"
                                } else {
                                    societyName
                                }
                        binding.textView18.text = displayText
                        binding.textView19.text = contactNo
                    }
                    .addOnFailureListener {
                        // Fallback if kitchen name fetch fails
                        binding.textViewName.text = userName.ifEmpty { "Chef" }
                        binding.textView18.text =
                                if (flatDetails.isNotEmpty()) "$societyName | $flatDetails"
                                else societyName
                        binding.textView19.text = contactNo
                    }
        } else {
            binding.textViewName.text = userName.ifEmpty { "Chef" }
            binding.textView18.text =
                    if (flatDetails.isNotEmpty()) "$societyName | $flatDetails" else societyName
            binding.textView19.text = contactNo
        }
    }

    private fun startListening() {
        val user = auth.currentUser ?: return
        val societyId = SharedPrefManager.getString("societyId")

        if (societyId.isEmpty()) {
            Toast.makeText(this, "Society ID not found", Toast.LENGTH_LONG).show()
            return
        }

        Log.d("ChefDashboard", "Starting listeners for societyId: $societyId, chefId: ${user.uid}")

        pendingListener =
                repo.listenPendingForSociety(
                        societyId = societyId,
                        onList = { list ->
                            Log.d("ChefDashboard", "New orders received: ${list.size}")
                            newOrdersAdapter.submitList(list)
                            // Update empty state visibility
                            if (currentTab == "new_orders") {
                                binding.tvEmptyNewOrders.visibility =
                                        if (list.isEmpty()) View.VISIBLE else View.GONE
                            }
                        },
                        onError = {
                            Log.e(
                                    "ChefDashboard",
                                    "Error loading pending orders: ${it.message}",
                                    it
                            )
                            Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                )

        activeListener =
                repo.listenActiveForChef(
                        chefId = user.uid,
                        onList = { list ->
                            Log.d("ChefDashboard", "Active orders received: ${list.size}")
                            activeOrdersAdapter.submitList(list)
                            // Update empty state visibility
                            if (currentTab == "my_orders") {
                                binding.tvEmptyMyOrders.visibility =
                                        if (list.isEmpty()) View.VISIBLE else View.GONE
                            }
                        },
                        onError = {
                            Log.e("ChefDashboard", "Error loading active orders: ${it.message}", it)
                            Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_LONG).show()
                        }
                )
    }

    private fun acceptRequest(request: ChefRequest) {
        val user = auth.currentUser ?: return
        val chefName = SharedPrefManager.getString("userName")
        val chefPhone = SharedPrefManager.getString("contactNo")

        uiScope.launch {
            try {
                repo.acceptRequestWithTransaction(
                        requestId = request.requestId,
                        chefId = user.uid,
                        chefName = chefName,
                        chefPhone = chefPhone
                )
                Toast.makeText(
                                this@ChefDashboardActivity,
                                "Order accepted successfully!",
                                Toast.LENGTH_SHORT
                        )
                        .show()
            } catch (e: IllegalStateException) {
                Toast.makeText(
                                this@ChefDashboardActivity,
                                "Order already taken",
                                Toast.LENGTH_SHORT
                        )
                        .show()
            } catch (e: Exception) {
                Log.e("ChefDashboard", "Error accepting request: ${e.message}", e)
                Toast.makeText(
                                this@ChefDashboardActivity,
                                "Failed: ${e.message}",
                                Toast.LENGTH_LONG
                        )
                        .show()
            }
        }
    }

    private fun markCompleted(request: ChefRequest) {
        uiScope.launch {
            try {
                repo.markCompleted(request.requestId)
                Toast.makeText(
                                this@ChefDashboardActivity,
                                "Order marked as completed!",
                                Toast.LENGTH_SHORT
                        )
                        .show()
            } catch (e: Exception) {
                Log.e("ChefDashboard", "Error marking completed: ${e.message}", e)
                Toast.makeText(
                                this@ChefDashboardActivity,
                                "Failed: ${e.message}",
                                Toast.LENGTH_LONG
                        )
                        .show()
            }
        }
    }

    private fun toggleCard() {
        if (isExpanded) {
            collapseCard(binding.cardExpandMoredetails)
        } else {
            expandCard(binding.cardExpandMoredetails)
        }
        isExpanded = !isExpanded
    }

    private fun expandCard(card: CardView) {
        card.visibility = View.VISIBLE
        val animator =
                ValueAnimator.ofInt(0, targetHeight).apply {
                    duration = 300
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { valueAnimator ->
                        card.layoutParams.height = valueAnimator.animatedValue as Int
                        card.requestLayout()
                    }
                }
        animator.start()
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
        binding.drawerLayoutChef.openDrawer(GravityCompat.START)
    }

    private fun handleMenuItemClick(menuItem: MenuItem) {
        when (menuItem.itemId) {
            R.id.item_menu_settings -> {
                // Navigate to settings - you can implement this if needed
                Toast.makeText(this, "Settings - Coming soon", Toast.LENGTH_SHORT).show()
            }
            R.id.item_menu_visitor -> {
                Toast.makeText(this, "Visitors - Coming soon", Toast.LENGTH_SHORT).show()
            }
            R.id.item_menu_events -> {
                Toast.makeText(this, "Events - Coming soon", Toast.LENGTH_SHORT).show()
            }
            R.id.item_menu_facilities -> {
                Toast.makeText(this, "Facilities - Coming soon", Toast.LENGTH_SHORT).show()
            }
            R.id.menu_logout -> {
                logout()
            }
            else -> Toast.makeText(this, "Unknown Item", Toast.LENGTH_SHORT).show()
        }
        binding.drawerLayoutChef.closeDrawer(GravityCompat.START)
    }

    private fun logout() {
        FirebaseAuth.getInstance().signOut()
        // Clear SharedPreferences
        SharedPrefManager.clear()
        // Navigate to login
        val intent =
                Intent(this, com.livein.tenant.ui.main.MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
        startActivity(intent)
        finish()
    }

    override fun navigateTo(destination: Destination, sharedElements: Map<View, String>?) {
        // Navigation implementation if needed
        when (destination) {
            else -> {
                // Handle other destinations if needed
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        val dbRef = FirebaseDatabase.getInstance().getReference("ChefRequests")
        pendingListener?.let { dbRef.removeEventListener(it) }
        activeListener?.let { dbRef.removeEventListener(it) }
    }

    override fun onBackPressed() {
        if (binding.drawerLayoutChef.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayoutChef.closeDrawer(GravityCompat.START)
        } else {
            super.onBackPressed()
        }
    }
}
