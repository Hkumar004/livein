package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
// Note: FragmentExploreShopsBinding import removed to avoid compile-time dependency on generated class
// Will use fully qualified name where needed
import com.livein.tenant.shops.ui.adapters.ShopListAdapter
import com.livein.tenant.shops.ui.viewmodels.ExploreShopsViewModel
import kotlinx.coroutines.launch

class ExploreShopsFragment : Fragment() {

    // Using manual view inflation instead of binding due to multi-dex issues
    private var rootView: View? = null
    
    private var filterType: String? = null
    private var category: String? = null
    private var hideBackButton: Boolean = false
    private var customTitle: String? = null
    
    // Argument keys
    private val argFilterType = "filterType"
    private val argCategory = "category"
    private val argHideBackButton = "hide_back_button"
    private val argCustomTitle = "custom_title"
    
    private val viewModel: ExploreShopsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ExploreShopsViewModel(filterType ?: "", category ?: "") as T
            }
        }
    }
    
    private var navigator: AppNavigator? = null
    private lateinit var shopAdapter: ShopListAdapter

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        filterType = arguments?.getString(argFilterType)
        category = arguments?.getString(argCategory)
        hideBackButton = arguments?.getBoolean(argHideBackButton, false) ?: false
        customTitle = arguments?.getString(argCustomTitle)
        
        // Fallback: Support old shop_type argument for backward compatibility
        if (filterType == null && category == null) {
            val shopType = arguments?.getString("shop_type")
            if (shopType != null) {
                filterType = when (shopType) {
                    "society_shop" -> "Local"
                    "city_shop" -> "City"
                    else -> "Local"
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Use manual inflation since binding class has multi-dex issues
        rootView = inflater.inflate(com.livein.tenant.shops.R.layout.fragment_explore_shops, container, false)
        return rootView as View
    }
    
    // Helper to get views with or without binding
    private fun <T : View> findView(id: Int): T {
        val viewToSearch = rootView ?: throw IllegalStateException("Root view not available")
        return viewToSearch.findViewById(id) ?: throw IllegalStateException("View not found: $id")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeViewModel()
        setupListeners()
    }

    private fun setupRecyclerView() {
        shopAdapter = ShopListAdapter { shop ->
            navigator?.navigateTo(Destination.ProductList(shop.shopId))
        }
        val recyclerView = findView<androidx.recyclerview.widget.RecyclerView>(com.livein.tenant.shops.R.id.shopsRecyclerView)
        recyclerView.apply {
            // Use GridLayoutManager with 2 columns for modern grid layout
            layoutManager = GridLayoutManager(requireContext(), 2).apply {
                // Add spacing between items
            }
            adapter = shopAdapter
            // Add item decoration for spacing
            val spacing = try {
                resources.getDimensionPixelSize(com.livein.tenant.shops.R.dimen.spacing_8)
            } catch (e: Exception) {
                // Fallback if dimension not found
                val spacingDp = 8
                val scale = resources.displayMetrics.density
                (spacingDp * scale + 0.5f).toInt()
            }
            if (itemDecorationCount == 0) {
                addItemDecoration(object : androidx.recyclerview.widget.RecyclerView.ItemDecoration() {
                    override fun getItemOffsets(
                        outRect: android.graphics.Rect,
                        view: android.view.View,
                        parent: androidx.recyclerview.widget.RecyclerView,
                        state: androidx.recyclerview.widget.RecyclerView.State
                    ) {
                        outRect.set(spacing, spacing, spacing, spacing)
                    }
                })
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.shops.collect { resource ->
                        val progressBar = findView<View>(com.livein.tenant.shops.R.id.progressBar)
                        val shopsRecyclerView = findView<androidx.recyclerview.widget.RecyclerView>(com.livein.tenant.shops.R.id.shopsRecyclerView)
                        val emptyShopsMessage = findView<TextView>(com.livein.tenant.shops.R.id.emptyShopsMessage)
                        
                        when (resource) {
                            is Resource.Loading -> {
                                progressBar.visibility = View.VISIBLE
                                shopsRecyclerView.visibility = View.GONE
                                emptyShopsMessage.visibility = View.GONE
                            }
                            is Resource.Success -> {
                                progressBar.visibility = View.GONE
                                if (resource.data.isEmpty()) {
                                    shopsRecyclerView.visibility = View.GONE
                                    emptyShopsMessage.visibility = View.VISIBLE
                                } else {
                                    shopsRecyclerView.visibility = View.VISIBLE
                                    emptyShopsMessage.visibility = View.GONE
                                    shopAdapter.submitList(resource.data)
                                }
                            }
                            is Resource.Error -> {
                                progressBar.visibility = View.GONE
                                shopsRecyclerView.visibility = View.GONE
                                emptyShopsMessage.visibility = View.VISIBLE
                                if (emptyShopsMessage is TextView) {
                                    emptyShopsMessage.text = resource.message ?: "Error loading shops."
                                }
                                Toast.makeText(requireContext(), resource.message ?: "Error loading shops", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
                
                // Removed userHasShop observation - Create Shop button is always visible
                // Users can create multiple shops, so button stays visible always
            }
        }
    }

    private fun setupListeners() {
        val imgBack = findView<ImageButton>(com.livein.tenant.shops.R.id.img_back)
        val pageTitle = findView<TextView>(com.livein.tenant.shops.R.id.textPageTitle_explore_shops)
        val myShopButton = findView<Button>(com.livein.tenant.shops.R.id.myShopButton)
        val createShopButton = findView<Button>(com.livein.tenant.shops.R.id.createShopButton)
        val myOrdersButton = findView<com.google.android.material.button.MaterialButton>(com.livein.tenant.shops.R.id.myOrdersButton)
        val cartButton = findView<com.google.android.material.button.MaterialButton>(com.livein.tenant.shops.R.id.cartButton)
        val cartButtonContainer = findView<View>(com.livein.tenant.shops.R.id.cartButtonContainer)
        val dividerView = findView<View>(com.livein.tenant.shops.R.id.dividerView)
        
        // Hide back button if requested (when embedded in another fragment)
        if (hideBackButton) {
            imgBack.visibility = View.GONE
        } else {
            imgBack.setOnClickListener {
                navigator?.navigateTo(Destination.HomeFragment)
            }
        }
        
        // Set custom title if provided
        if (!customTitle.isNullOrEmpty()) {
            pageTitle.text = customTitle
        }

        // Hide My Shop button - users can directly click on their shop in the list
        myShopButton.visibility = View.GONE

        // Gate Create Shop button: only approved shop_owner can see it
        gateCreateShopButton(createShopButton)

        createShopButton.setOnClickListener {
            // Determine shopType from filterType
            val shopType = when (filterType) {
                "Local" -> "society_shop"
                "City" -> "city_shop"
                else -> "society_shop"
            }
            navigator?.navigateTo(Destination.CreateShopFragment(shopType))
        }
        
        // Update button text based on filterType
        when (filterType) {
            "Local" -> {
                (createShopButton as? Button)?.text = "Create Society Shop"
            }
            "City" -> {
                (createShopButton as? Button)?.text = "Create City Shop"
            }
            else -> {
                (createShopButton as? Button)?.text = "Create Shop"
            }
        }

        myOrdersButton.setOnClickListener {
            navigator?.navigateTo(Destination.CustomerOrders)
        }

        cartButton.setOnClickListener {
            navigator?.navigateTo(Destination.Cart)
        }

        // Setup shop owner button visibility - hide "My Shop Orders" button (now in bottom nav)
        // For shop owners, hide regular user buttons (My Orders, Cart)
        setupShopOwnerButtons(myOrdersButton, cartButtonContainer, dividerView)
    }

    private fun gateCreateShopButton(createShopButton: Button) {
        // Hide button immediately to prevent brief appearance for non-shop owners
        createShopButton.visibility = View.GONE
        
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            return
        }
        val ref = FirebaseDatabase.getInstance().reference.child("users").child(uid)
        ref.get().addOnSuccessListener { snapshot ->
            if (!isAdded || rootView == null) return@addOnSuccessListener
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            val isApprovedShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))
            val isPendingShopOwner = (role == "shop_owner" && status.equals("pending", ignoreCase = true))
            if (isApprovedShopOwner) {
                createShopButton.visibility = View.VISIBLE
            } else {
                createShopButton.visibility = View.GONE
                // Only show toast for pending shop owners, not for tenants/users who can view and order
                if (isPendingShopOwner) {
                    Toast.makeText(requireContext(), "Your Shop Owner account is pending approval.", Toast.LENGTH_LONG).show()
                }
                // Tenants and other users can view shops and order products - no restriction message needed
            }
        }.addOnFailureListener {
            createShopButton.visibility = View.GONE
        }
    }

    private fun setupShopOwnerButtons(
        myOrdersButton: com.google.android.material.button.MaterialButton,
        cartButtonContainer: View,
        dividerView: View
    ) {
        // Set initial state: show regular buttons by default
        myOrdersButton.visibility = View.VISIBLE
        cartButtonContainer.visibility = View.VISIBLE
        dividerView.visibility = View.VISIBLE
        
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            // Not logged in - keep default state (regular buttons visible)
            return
        }

        val ref = FirebaseDatabase.getInstance().reference.child("users").child(uid)
        ref.get().addOnSuccessListener { snapshot ->
            if (!isAdded || rootView == null) return@addOnSuccessListener
            
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            val isShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))

            if (isShopOwner) {
                // Shop owner: Hide orders/cart buttons (they use bottom nav "My Shop Orders" instead)
                myOrdersButton.visibility = View.GONE
                cartButtonContainer.visibility = View.GONE
                dividerView.visibility = View.GONE
            } else {
                // Regular user: Show orders/cart buttons
                myOrdersButton.visibility = View.VISIBLE
                cartButtonContainer.visibility = View.VISIBLE
                dividerView.visibility = View.VISIBLE
            }
        }.addOnFailureListener {
            if (!isAdded || rootView == null) return@addOnFailureListener
            // On error, default to regular user view
            myOrdersButton.visibility = View.VISIBLE
            cartButtonContainer.visibility = View.VISIBLE
            dividerView.visibility = View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        rootView = null
    }
}
