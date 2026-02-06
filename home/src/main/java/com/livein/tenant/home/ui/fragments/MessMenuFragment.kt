package com.livein.tenant.home.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.tabs.TabLayout
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.home.databinding.FragmentMessMenuBinding
import com.livein.tenant.home.data.model.MenuRoot
import com.livein.tenant.home.data.model.MenuUiItem
import com.livein.tenant.home.ui.adapters.MenuAdapter
import com.livein.tenant.home.ui.viewmodels.MenuUiState
import com.livein.tenant.home.ui.viewmodels.SubscriptionViewModel
import kotlinx.coroutines.flow.collect
import java.util.*

class MessMenuFragment : Fragment() {

    private var _binding: FragmentMessMenuBinding? = null
    private val binding get() = _binding!!

    private var currentMenu: MenuRoot? = null
    private lateinit var menuAdapter: MenuAdapter
    private val viewModel: SubscriptionViewModel by viewModels()
    
    private val daysOfWeek = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMessMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        menuAdapter = MenuAdapter()
        binding.rvMenuItems.layoutManager = LinearLayoutManager(context)
        binding.rvMenuItems.adapter = menuAdapter

        setupDayTabs()
        setupSubscribeButton()
        observeViewModel()
        viewModel.fetchMenuData()
    }

    private fun setupSubscribeButton() {
        binding.btnSubscribe.setOnClickListener {
            (activity as? AppNavigator)?.navigateTo(Destination.SubscriptionFragment)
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

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.menuState.collect { state ->
                when (state) {
                    is MenuUiState.Loading -> {
                        // Show loading if needed
                    }
                    is MenuUiState.Success -> {
                        currentMenu = state.menu
                        val selectedTab = binding.tabDays.getTabAt(binding.tabDays.selectedTabPosition)
                        selectedTab?.let { updateMenuForSelectedDay(it.text.toString()) }
                    }
                    is MenuUiState.Error -> {
                        Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                    }
                }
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
