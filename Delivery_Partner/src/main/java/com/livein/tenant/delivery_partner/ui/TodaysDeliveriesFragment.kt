package com.livein.tenant.delivery_partner.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.MaterialDatePicker
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.delivery_partner.R
import com.livein.tenant.delivery_partner.databinding.FragmentTodaysDeliveriesBinding
import com.livein.tenant.delivery_partner.repository.DeliveryRepository
import com.livein.tenant.delivery_partner.utils.DateHelper
import java.util.*
import kotlinx.coroutines.launch

class TodaysDeliveriesFragment : Fragment() {

    private var _binding: FragmentTodaysDeliveriesBinding? = null
    private val binding
        get() = _binding!!

    private val repository = DeliveryRepository()
    private lateinit var adapter: DeliveryAssignmentAdapter

    private var currentDate: String = DateHelper.getTodayDateString()

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTodaysDeliveriesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
        loadDeliveries()

        // Set initial date text
        binding.btnSelectDate.text = DateHelper.formatDateForDisplay(currentDate)
    }

    private fun setupRecyclerView() {
        adapter = DeliveryAssignmentAdapter { assignment ->
            val bundle =
                    Bundle().apply {
                        putString("assignmentId", assignment.id)
                        putString("childName", assignment.childName)
                        putString("societyId", assignment.societyId)
                        putString("subscriptionId", assignment.subscriptionId)
                        putString("date", assignment.date)
                        putString("status", assignment.status)
                        putString("cancellationReason", assignment.cancellationReason)
                    }
            findNavController()
                    .navigate(
                            R.id.action_todaysDeliveriesFragment_to_deliveryDetailFragment,
                            bundle
                    )
        }
        binding.rvAssignments.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAssignments.adapter = adapter
    }

    private fun setupListeners() {
        binding.swipeRefresh.setOnRefreshListener { loadDeliveries() }

        binding.btnSelectDate.setOnClickListener { showDatePicker() }
    }

    private fun showDatePicker() {
        val dateInMillis =
                DateHelper.firebaseStringToDate(currentDate)?.time ?: System.currentTimeMillis()

        val datePicker =
                MaterialDatePicker.Builder.datePicker()
                        .setTitleText(getString(R.string.select_date))
                        .setSelection(dateInMillis)
                        .build()

        datePicker.addOnPositiveButtonClickListener { selection ->
            currentDate = DateHelper.dateToFirebaseString(Date(selection))
            binding.btnSelectDate.text = DateHelper.formatDateForDisplay(currentDate)
            loadDeliveries()
        }

        datePicker.show(parentFragmentManager, "DATE_PICKER")
    }

    private fun loadDeliveries() {
        val userId = SharedPrefManager.getString(SharedPrefManager.KEY_USER_ID)

        if (userId.isEmpty()) {
            Toast.makeText(requireContext(), R.string.error_no_user_data, Toast.LENGTH_SHORT).show()
            binding.swipeRefresh.isRefreshing = false
            return
        }

        binding.swipeRefresh.isRefreshing = true
        viewLifecycleOwner.lifecycleScope.launch {
            val assignments = repository.fetchAssignments(userId, currentDate)
            adapter.submitList(assignments)

            updateStats(assignments)

            binding.layoutEmptyState.visibility =
                    if (assignments.isEmpty()) View.VISIBLE else View.GONE
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun updateStats(
            assignments: List<com.livein.tenant.delivery_partner.model.DeliveryAssignment>
    ) {
        val total = assignments.size
        val delivered =
                assignments.count { it.status == "delivered_to_child" || it.status == "delivered" }
        val pending = total - delivered - assignments.count { it.status == "cancelled" }

        binding.tvStatsTotal.text = total.toString()
        binding.tvStatsPending.text = pending.toString()
        binding.tvStatsDelivered.text = delivered.toString()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
