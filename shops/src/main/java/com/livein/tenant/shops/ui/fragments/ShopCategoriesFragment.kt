package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.shops.R
import com.livein.tenant.shops.databinding.FragmentShopCategoriesBinding
import com.livein.tenant.shops.ui.adapters.ShopCategoryAdapter
import com.livein.tenant.shops.ui.viewmodels.ShopCategoriesViewModel
import kotlinx.coroutines.launch

class ShopCategoriesFragment : Fragment() {

    private var _binding: FragmentShopCategoriesBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    private val viewModel: ShopCategoriesViewModel by viewModels()
    
    private var filterType: String = "Local" // Default to "Local"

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
        // Get filterType from arguments
        filterType = arguments?.getString("filterType") ?: "Local"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentShopCategoriesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupUI()
        setupRecyclerView()
        observeViewModel()
    }
    
    private fun setupUI() {
        // Update title based on filter type
        val title = when (filterType) {
            "Local" -> "Local Shop Categories"
            "City" -> "City Shop Categories"
            else -> "Shop Categories"
        }
        binding.textTitleCategories.text = title
        binding.textSubtitleCategories.text = "Discover shops near you"
        
        // Load categories
        viewModel.loadCategories(requireContext())
    }
    
    private fun setupRecyclerView() {
        val adapter = ShopCategoryAdapter { category ->
            // Navigate to ExploreShopsFragment with filterType and category
            navigator?.navigateTo(Destination.ExploreShops(filterType = filterType, category = category))
        }
        
        binding.recyclerViewCategories.apply {
            layoutManager = GridLayoutManager(requireContext(), 3)
            this.adapter = adapter
            val spacing = resources.getDimensionPixelSize(R.dimen.spacing_12)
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
                viewModel.categories.collect { categories ->
                    if (categories.isNotEmpty()) {
                        binding.progressBarCategories.visibility = View.GONE
                        (binding.recyclerViewCategories.adapter as? ShopCategoryAdapter)?.submitList(categories)
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

