package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment.Companion.findNavController
import com.livein.tenant.homemaker.databinding.FragmentHomemakerBinding
import com.livein.tenant.homemaker.model.MenuRoot
import com.livein.tenant.homemaker.model.MenuUiItem
import com.google.android.material.tabs.TabLayout
import java.util.*

class HomeMakerFragment : Fragment() {

    private var _binding: FragmentHomemakerBinding? = null
    private val binding
        get() = _binding!!

    private var currentMenu: MenuRoot? = null
    private lateinit var menuAdapter: com.livein.tenant.homemaker.adapter.MenuAdapter
    
    private val daysOfWeek = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomemakerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        menuAdapter = com.livein.tenant.homemaker.adapter.MenuAdapter()
        binding.rvMenuItems.layoutManager =
                androidx.recyclerview.widget.LinearLayoutManager(context)
        binding.rvMenuItems.adapter = menuAdapter

        setupDayTabs()
        fetchMenuData()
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

        // Select current day
        val calendar = Calendar.getInstance()
        val dayIndex = when (calendar.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
        binding.tabDays.getTabAt(dayIndex)?.select()
    }

    private fun fetchMenuData() {
        val repository = com.livein.tenant.homemaker.repository.MenuRepository()

        lifecycleScope.launchWhenStarted {
            val result = repository.getActiveMenu()
            result
                    .onSuccess { menu ->
                        currentMenu = menu
                        val selectedTab = binding.tabDays.getTabAt(binding.tabDays.selectedTabPosition)
                        selectedTab?.let { updateMenuForSelectedDay(it.text.toString()) }
                    }
                    .onFailure {
                        android.widget.Toast.makeText(
                                        context,
                                        "Failed to load menu: ${it.message}",
                                        android.widget.Toast.LENGTH_SHORT
                                )
                                .show()
                    }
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
