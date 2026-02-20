package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.homemaker.R
import com.livein.tenant.homemaker.databinding.FragmentMenuBinding
import com.livein.tenant.homemaker.model.MenuRoot
import com.livein.tenant.homemaker.model.MenuUiItem
import com.google.android.material.tabs.TabLayout
import com.livein.tenant.homemaker.repository.MenuRepository
import kotlinx.coroutines.launch
import java.util.*

class MenuFragment : Fragment() {

    private var _binding: FragmentMenuBinding? = null
    private val binding
        get() = _binding!!

    private var currentMenu: MenuRoot? = null
    private lateinit var menuAdapter: com.livein.tenant.homemaker.adapter.MenuAdapter
    private lateinit var repository: MenuRepository
    
    // Only Monday-Saturday (no Sunday)
    private val daysOfWeek = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): androidx.swiperefreshlayout.widget.SwipeRefreshLayout {
        _binding = FragmentMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repository = MenuRepository()

        menuAdapter = com.livein.tenant.homemaker.adapter.MenuAdapter()
        binding.rvMenuItems.layoutManager =
                androidx.recyclerview.widget.LinearLayoutManager(context)
        binding.rvMenuItems.adapter = menuAdapter

        setupDayTabs()
        setupSwipeRefresh()
        fetchMenuData()
    }

    private fun setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            fetchMenuData()
        }
    }

    private fun setupDayTabs() {
        daysOfWeek.forEach { day ->
            binding.tabDays.addTab(binding.tabDays.newTab().setText(day))
        }

        binding.tabDays.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                tab?.let { updateMenuForSelectedDay(it.text.toString()) }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })

        // Select current day (or Monday if Sunday)
        val calendar = Calendar.getInstance()
        val dayIndex = when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 0 // Default to Monday if Sunday
            else -> 0
        }
        binding.tabDays.getTabAt(dayIndex)?.select()
    }

    private fun fetchMenuData() {
        binding.swipeRefresh.isRefreshing = true

        lifecycleScope.launch {
            val result = repository.getActiveMenu()
            result
                    .onSuccess { menu ->
                        currentMenu = menu
                        
                        // Update menu info
                        binding.tvMenuName.text = menu.menuInfo.menuName
                        binding.tvLunchPrice.text = getString(R.string.lunch_price, menu.pricing.lunchPrice)
                        binding.tvMenuName.visibility = View.VISIBLE
                        binding.tvLunchPrice.visibility = View.VISIBLE
                        binding.tvNoMenu.visibility = View.GONE
                        
                        val selectedTab = binding.tabDays.getTabAt(binding.tabDays.selectedTabPosition)
                        selectedTab?.let { updateMenuForSelectedDay(it.text.toString()) }
                    }
                    .onFailure {
                        binding.tvMenuName.visibility = View.GONE
                        binding.tvLunchPrice.visibility = View.GONE
                        binding.tvNoMenu.visibility = View.VISIBLE
                        binding.tvNoMenu.text = getString(R.string.no_menu_message)
                        
                        Toast.makeText(
                                        context,
                                        getString(R.string.error_loading_menu, it.message),
                                        Toast.LENGTH_SHORT
                                )
                                .show()
                    }
            
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun updateMenuForSelectedDay(dayName: String) {
        val menu = currentMenu ?: return
        val dayKey = dayName.lowercase()
        val dayEntry = menu.days[dayKey]
        
        val uiItems = mutableListOf<MenuUiItem>()
        dayEntry?.meals?.forEach { (mealType, mealEntry) ->
            if (mealEntry.isAvailable) {
                mealEntry.items.forEach { foodItem ->
                    uiItems.add(MenuUiItem(foodItem, mealType))
                }
            }
        }
        menuAdapter.submitList(uiItems)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
