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
import androidx.recyclerview.widget.LinearLayoutManager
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
    
    private var shopType: String? = null
    private var hideBackButton: Boolean = false
    private var customTitle: String? = null
    
    // Removed companion object to avoid multi-dex class loading issues
    // Using a private constant instead
    private val argShopType = "shop_type"
    private val argHideBackButton = "hide_back_button"
    private val argCustomTitle = "custom_title"
    
    private val viewModel: ExploreShopsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return ExploreShopsViewModel(shopType) as T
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
        shopType = arguments?.getString(argShopType)
        hideBackButton = arguments?.getBoolean(argHideBackButton, false) ?: false
        customTitle = arguments?.getString(argCustomTitle)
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
            layoutManager = LinearLayoutManager(requireContext())
            adapter = shopAdapter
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
        val myOrdersButton = findView<TextView>(com.livein.tenant.shops.R.id.myOrdersButton)
        val cartButton = findView<TextView>(com.livein.tenant.shops.R.id.cartButton)
        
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

        createShopButton.setOnClickListener {
            navigator?.navigateTo(Destination.CreateShopFragment(shopType ?: "society_shop"))
        }
        
        // Update button text based on shop type
        when (shopType) {
            "society_shop" -> {
                (createShopButton as? Button)?.text = "Create Society Shop"
            }
            "city_shop" -> {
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        rootView = null
    }
}
