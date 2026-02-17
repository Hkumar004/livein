package com.livein.tenant.delivery_partner.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.tabs.TabLayout
import com.livein.tenant.delivery_partner.R
import com.livein.tenant.delivery_partner.databinding.FragmentDeliveryMenuBinding
import com.livein.tenant.delivery_partner.model.MenuRoot
import com.livein.tenant.delivery_partner.model.MenuUiItem
import com.livein.tenant.delivery_partner.repository.MenuRepository
import kotlinx.coroutines.launch

class DeliveryMenuFragment : Fragment() {

    private var _binding: FragmentDeliveryMenuBinding? = null
    private val binding
        get() = _binding!!

    private val repository = MenuRepository()
    private lateinit var adapter: MenuAdapter

    private var currentMenu: MenuRoot? = null
    private val daysList =
            listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday")

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeliveryMenuBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupTabs()
        setupListeners()
        loadMenu()
    }

    private fun setupRecyclerView() {
        adapter = MenuAdapter(emptyList())
        binding.rvMenuItems.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMenuItems.adapter = adapter
    }

    private fun setupTabs() {
        daysList.forEach { day ->
            binding.tabDays.addTab(
                    binding.tabDays.newTab().setText(day.replaceFirstChar { it.uppercase() })
            )
        }

        binding.tabDays.addOnTabSelectedListener(
                object : TabLayout.OnTabSelectedListener {
                    override fun onTabSelected(tab: TabLayout.Tab?) {
                        tab?.position?.let { displayMenuForDay(daysList[it]) }
                    }
                    override fun onTabUnselected(tab: TabLayout.Tab?) {}
                    override fun onTabReselected(tab: TabLayout.Tab?) {}
                }
        )
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener { loadMenu() }
    }

    private fun loadMenu() {
        binding.swipeRefresh.isRefreshing = true
        lifecycleScope.launch {
            repository
                    .getActiveMenu()
                    .onSuccess { menu ->
                        currentMenu = menu
                        binding.tvMenuName.text = menu.menuInfo.menuName
                        binding.tvMenuName.visibility = View.VISIBLE
                        binding.tvLunchPrice.text =
                                getString(R.string.lunch_price, menu.pricing.lunchPrice)
                        binding.tvLunchPrice.visibility = View.VISIBLE

                        val selectedDayIndex = binding.tabDays.selectedTabPosition
                        if (selectedDayIndex != -1) {
                            displayMenuForDay(daysList[selectedDayIndex])
                        }
                    }
                    .onFailure {
                        binding.tvNoMenu.visibility = View.VISIBLE
                        Toast.makeText(
                                        requireContext(),
                                        R.string.error_loading_menu,
                                        Toast.LENGTH_SHORT
                                )
                                .show()
                    }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun displayMenuForDay(day: String) {
        val menu = currentMenu ?: return
        val dayEntry = menu.days[day]
        val uiItems = mutableListOf<MenuUiItem>()

        dayEntry?.meals?.forEach { (mealType, mealEntry) ->
            if (mealEntry.isAvailable) {
                mealEntry.items.forEach { item ->
                    uiItems.add(MenuUiItem(item, mealType.replaceFirstChar { it.uppercase() }))
                }
            }
        }

        adapter.updateItems(uiItems)
        binding.tvNoMenu.visibility = if (uiItems.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
