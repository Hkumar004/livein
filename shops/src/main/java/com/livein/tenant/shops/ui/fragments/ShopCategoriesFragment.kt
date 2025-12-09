package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.shops.R
import com.livein.tenant.shops.data.model.AdData
import com.livein.tenant.shops.databinding.FragmentShopCategoriesBinding
import com.livein.tenant.shops.ui.adapters.AdsCarouselAdapter
import com.livein.tenant.shops.ui.adapters.ShopCategoryAdapter
import com.livein.tenant.shops.ui.viewmodels.ShopCategoriesViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ShopCategoriesFragment : Fragment() {

    private var _binding: FragmentShopCategoriesBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    private val viewModel: ShopCategoriesViewModel by viewModels()
    
    private var filterType: String = "Local" // Default to "Local"
    
    private var adsAdapter: AdsCarouselAdapter? = null
    private var autoScrollJob: Job? = null
    private var adsValueEventListener: ValueEventListener? = null
    private val maxAdsToShow = 3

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
        setupAdsCarousel()
        setupRecyclerView()
        observeViewModel()
        fetchAds()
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

    override fun onPause() {
        super.onPause()
        stopAutoScroll()
        // Pause video players when fragment is paused
        adsAdapter?.currentList?.forEach { ad ->
            if (ad.mediaType.lowercase() == AdData.MEDIA_TYPE_VIDEO.lowercase()) {
                // Video player will be handled by ViewPager2's onViewRecycled
            }
        }
    }

    override fun onResume() {
        super.onResume()
        startAutoScroll()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopAutoScroll()
        removeAdsListener()
        _binding = null
    }

    private fun setupAdsCarousel() {
        adsAdapter = AdsCarouselAdapter { ad ->
            handleAdClick(ad)
        }

        binding.viewPagerAds.adapter = adsAdapter

        // Handle user interaction to reset auto-scroll
        binding.viewPagerAds.registerOnPageChangeCallback(object :
            androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                resetAutoScroll()
            }
        })

        // Also reset on touch
        binding.viewPagerAds.setOnTouchListener { _, _ ->
            resetAutoScroll()
            false
        }
    }

    private fun fetchAds() {
        val adsRef = FirebaseDatabase.getInstance().reference.child("ads")
        
        Log.d("ShopCategoriesFragment", "Starting to fetch ads from Firebase...")
        
        adsValueEventListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                Log.d("ShopCategoriesFragment", "Ads snapshot received. Has children: ${snapshot.exists()}")
                
                if (!snapshot.exists()) {
                    Log.w("ShopCategoriesFragment", "No ads found in Firebase at /ads path")
                    activity?.runOnUiThread {
                        binding.adsCarouselContainer.visibility = View.GONE
                        stopAutoScroll()
                    }
                    return
                }
                
                val allAds = mutableListOf<AdData>()
                var totalAdsFound = 0
                var invalidAdsCount = 0
                
                snapshot.children.forEach { child ->
                    totalAdsFound++
                    val ad = child.getValue(AdData::class.java)
                    ad?.let {
                        val effectiveMediaType = it.getEffectiveMediaType()
                        Log.d("ShopCategoriesFragment", "Processing ad: ${it.title}")
                        Log.d("ShopCategoriesFragment", "  - isActive: ${it.isActive}")
                        Log.d("ShopCategoriesFragment", "  - mediaType: '${it.mediaType}' (effective: '$effectiveMediaType')")
                        Log.d("ShopCategoriesFragment", "  - imageUrl: ${if (it.imageUrl.isNullOrBlank()) "empty" else "present"}")
                        Log.d("ShopCategoriesFragment", "  - videoUrl: ${if (it.videoUrl.isNullOrBlank()) "empty" else "present"}")
                        Log.d("ShopCategoriesFragment", "  - startDate: ${it.startDate}")
                        Log.d("ShopCategoriesFragment", "  - endDate: ${it.endDate}")
                        
                        val isValid = it.isValid()
                        val hasValidMedia = it.hasValidMedia()
                        
                        if (!isValid) {
                            if (!it.isActive) {
                                Log.w("ShopCategoriesFragment", "  - Ad is not active")
                            } else {
                                val now = System.currentTimeMillis()
                                Log.w("ShopCategoriesFragment", "  - Date validation failed. Current time: $now")
                                Log.w("ShopCategoriesFragment", "  - Start date: ${it.startDate}")
                                Log.w("ShopCategoriesFragment", "  - End date: ${it.endDate}")
                            }
                        }
                        
                        if (!hasValidMedia) {
                            Log.w("ShopCategoriesFragment", "  - No valid media URL found")
                        }
                        
                        Log.d("ShopCategoriesFragment", "  - Final validation: isValid=$isValid, hasValidMedia=$hasValidMedia")
                        
                        // Filter: isActive, valid date range, has valid media
                        if (isValid && hasValidMedia) {
                            allAds.add(it)
                            Log.d("ShopCategoriesFragment", "✓ Ad added to list: ${it.title}")
                        } else {
                            invalidAdsCount++
                            Log.w("ShopCategoriesFragment", "✗ Ad filtered out: ${it.title}")
                        }
                    } ?: run {
                        Log.w("ShopCategoriesFragment", "Failed to parse ad from child: ${child.key}")
                    }
                }

                Log.d("ShopCategoriesFragment", "Total ads found: $totalAdsFound, Valid ads: ${allAds.size}, Invalid ads: $invalidAdsCount")

                // Filter by section if needed (for now, show all active ads)
                // You can add section filtering here if needed
                // val filteredAds = allAds.filter { it.section == "home" || it.section.isEmpty() }

                // Limit to maxAdsToShow
                val limitedAds = allAds.take(maxAdsToShow)

                Log.d("ShopCategoriesFragment", "Final ads to display: ${limitedAds.size}")

                // Ensure UI updates happen on main thread
                activity?.runOnUiThread {
                    if (limitedAds.isNotEmpty()) {
                        Log.d("ShopCategoriesFragment", "Showing ads carousel with ${limitedAds.size} ads")
                        binding.adsCarouselContainer.visibility = View.VISIBLE
                        adsAdapter?.submitList(limitedAds)
                        startAutoScroll()
                    } else {
                        Log.w("ShopCategoriesFragment", "No valid ads to display. Hiding carousel.")
                        binding.adsCarouselContainer.visibility = View.GONE
                        stopAutoScroll()
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("ShopCategoriesFragment", "Error fetching ads: ${error.message}", error.toException())
                activity?.runOnUiThread {
                    binding.adsCarouselContainer.visibility = View.GONE
                }
            }
        }

        adsRef.addValueEventListener(adsValueEventListener!!)
    }

    private fun removeAdsListener() {
        adsValueEventListener?.let {
            FirebaseDatabase.getInstance().reference.child("ads").removeEventListener(it)
            adsValueEventListener = null
        }
    }

    private fun handleAdClick(ad: AdData) {
        val redirectUrl = ad.redirectUrl
        if (!redirectUrl.isNullOrBlank()) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(redirectUrl))
                startActivity(intent)
            } catch (e: Exception) {
                Log.e("ShopCategoriesFragment", "Error opening ad URL: ${e.message}")
            }
        }
    }

    private fun startAutoScroll() {
        stopAutoScroll() // Stop any existing job
        
        val adsList = adsAdapter?.currentList ?: return
        if (adsList.size <= 1) return // No need to scroll if 1 or 0 ads

        autoScrollJob = viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                delay(10000) // 10 seconds
                val currentItem = binding.viewPagerAds.currentItem
                val nextItem = (currentItem + 1) % adsList.size
                binding.viewPagerAds.setCurrentItem(nextItem, true)
            }
        }
    }

    private fun stopAutoScroll() {
        autoScrollJob?.cancel()
        autoScrollJob = null
    }

    private fun resetAutoScroll() {
        stopAutoScroll()
        startAutoScroll()
    }

}

