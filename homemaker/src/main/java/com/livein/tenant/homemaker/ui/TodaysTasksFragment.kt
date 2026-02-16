package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.MaterialDatePicker
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.homemaker.R
import com.livein.tenant.homemaker.adapter.MenuAdapter
import com.livein.tenant.homemaker.adapter.TaskAssignmentAdapter
import com.livein.tenant.homemaker.databinding.FragmentTodaysTasksBinding
import com.livein.tenant.homemaker.model.HomemakerAssignment
import com.livein.tenant.homemaker.model.MenuUiItem
import com.livein.tenant.homemaker.repository.HomemakerAssignmentRepository
import com.livein.tenant.homemaker.repository.MenuRepository
import com.livein.tenant.homemaker.utils.DateHelper
import kotlinx.coroutines.launch
import java.util.*

class TodaysTasksFragment : Fragment() {

    private var _binding: FragmentTodaysTasksBinding? = null
    private val binding get() = _binding!!

    private lateinit var taskAdapter: TaskAssignmentAdapter
    private lateinit var menuAdapter: MenuAdapter
    private lateinit var assignmentRepository: HomemakerAssignmentRepository
    private lateinit var menuRepository: MenuRepository

    private var currentDate: String = DateHelper.getTodayDateString()
    private var homemakerUid: String = ""
    private var societyId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTodaysTasksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize repositories
        assignmentRepository = HomemakerAssignmentRepository()
        menuRepository = MenuRepository()

        // Get user data
        homemakerUid = SharedPrefManager.getString(SharedPrefManager.KEY_USER_ID)
        societyId = SharedPrefManager.getString(SharedPrefManager.KEY_SOCIETY_ID)

        if (homemakerUid.isEmpty() || societyId.isEmpty()) {
            Toast.makeText(context, R.string.error_no_user_data, Toast.LENGTH_SHORT).show()
            return
        }

        setupUI()
        loadAssignments()
    }

    private fun setupUI() {
        // Setup task adapter
        taskAdapter = TaskAssignmentAdapter { assignment ->
            navigateToTaskDetail(assignment)
        }
        binding.rvAssignments.layoutManager = LinearLayoutManager(context)
        binding.rvAssignments.adapter = taskAdapter

        // Setup menu adapter
        menuAdapter = MenuAdapter()
        binding.rvMenuItems.layoutManager = LinearLayoutManager(context)
        binding.rvMenuItems.adapter = menuAdapter

        // Setup date picker button
        binding.btnSelectDate.text = DateHelper.formatDateForDisplay(currentDate)
        binding.btnSelectDate.setOnClickListener {
            showDatePicker()
        }

        // Setup swipe refresh
        binding.swipeRefresh.setOnRefreshListener {
            loadAssignments()
        }
    }

    private fun showDatePicker() {
        val dateInMillis = DateHelper.firebaseStringToDate(currentDate)?.time 
            ?: System.currentTimeMillis()

        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.select_date))
            .setSelection(dateInMillis)
            .build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            currentDate = DateHelper.dateToFirebaseString(Date(selection))
            binding.btnSelectDate.text = DateHelper.formatDateForDisplay(currentDate)
            loadAssignments()
        }

        datePicker.show(parentFragmentManager, "DATE_PICKER")
    }

    private fun loadAssignments() {
        binding.swipeRefresh.isRefreshing = true

        lifecycleScope.launch {
            val result = assignmentRepository.getAssignmentsForDate(homemakerUid, currentDate)

            result.onSuccess { assignments ->
                updateUI(assignments)
                loadMenuForDate()
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    getString(R.string.error_loading_tasks, error.message),
                    Toast.LENGTH_SHORT
                ).show()
                updateUI(emptyList())
            }

            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun updateUI(assignments: List<HomemakerAssignment>) {
        // Update stats
        val total = assignments.size
        val completed = assignments.count { HomemakerAssignment.isCompleted(it.status) }
        val pending = total - completed

        binding.tvStatsTotal.text = total.toString()
        binding.tvStatsPending.text = pending.toString()
        binding.tvStatsCompleted.text = completed.toString()

        // Update list
        taskAdapter.submitList(assignments)

        // Show/hide empty state
        if (assignments.isEmpty()) {
            binding.layoutEmptyState.visibility = View.VISIBLE
            binding.rvAssignments.visibility = View.GONE
        } else {
            binding.layoutEmptyState.visibility = View.GONE
            binding.rvAssignments.visibility = View.VISIBLE
        }
    }

    private fun loadMenuForDate() {
        val isSunday = DateHelper.isSunday(currentDate)
        val weekdayKey = DateHelper.getWeekdayKey(currentDate)

        // Check if we should show "What to cook today"
        val hasAssignments = taskAdapter.currentList.isNotEmpty()

        if (isSunday) {
            // Show "No work today" card
            binding.cardNoWorkToday.visibility = View.VISIBLE
            binding.cardWhatToCook.visibility = View.GONE
        } else if (hasAssignments) {
            // Monday-Saturday with tasks: show menu
            binding.cardNoWorkToday.visibility = View.GONE
            binding.cardWhatToCook.visibility = View.VISIBLE
            
            // Set day name
            binding.tvWhatToCookDay.text = weekdayKey.replaceFirstChar { 
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() 
            }

            // Load menu
            lifecycleScope.launch {
                val result = menuRepository.getActiveMenu()
                
                result.onSuccess { menu ->
                    val dayEntry = menu.days[weekdayKey]
                    val uiItems = mutableListOf<MenuUiItem>()
                    
                    dayEntry?.meals?.forEach { (mealType, mealEntry) ->
                        if (mealEntry.isAvailable) {
                            mealEntry.items.forEach { foodItem ->
                                uiItems.add(MenuUiItem(foodItem, mealType))
                            }
                        }
                    }
                    
                    if (uiItems.isNotEmpty()) {
                        menuAdapter.submitList(uiItems)
                        binding.rvMenuItems.visibility = View.VISIBLE
                        binding.tvNoMenu.visibility = View.GONE
                    } else {
                        binding.rvMenuItems.visibility = View.GONE
                        binding.tvNoMenu.visibility = View.VISIBLE
                    }
                }.onFailure {
                    binding.rvMenuItems.visibility = View.GONE
                    binding.tvNoMenu.visibility = View.VISIBLE
                }
            }
        } else {
            // Monday-Saturday without tasks: hide both cards
            binding.cardNoWorkToday.visibility = View.GONE
            binding.cardWhatToCook.visibility = View.GONE
        }
    }

    private fun navigateToTaskDetail(assignment: HomemakerAssignment) {
        val bundle = bundleOf(
            "assignmentId" to assignment.id,
            "childName" to assignment.childName,
            "societyId" to assignment.societyId,
            "subscriptionId" to assignment.subscriptionId,
            "date" to assignment.date,
            "status" to assignment.status
        )
        findNavController().navigate(R.id.action_todaysTasksFragment_to_taskDetailFragment, bundle)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
