package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.homemaker.R
import com.livein.tenant.homemaker.databinding.FragmentTaskDetailBinding
import com.livein.tenant.homemaker.model.HomemakerAssignment
import com.livein.tenant.homemaker.repository.HomemakerAssignmentRepository
import com.livein.tenant.homemaker.utils.DateHelper
import com.livein.tenant.homemaker.utils.HomemakerStatusHelper
import kotlinx.coroutines.launch

class TaskDetailFragment : Fragment() {

    private var _binding: FragmentTaskDetailBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: HomemakerAssignmentRepository
    private lateinit var assignment: HomemakerAssignment
    private var homemakerUid: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTaskDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repository = HomemakerAssignmentRepository()
        homemakerUid = SharedPrefManager.getString(SharedPrefManager.KEY_USER_ID)

        // Get assignment data from arguments
        assignment = HomemakerAssignment(
            id = arguments?.getString("assignmentId") ?: "",
            childName = arguments?.getString("childName") ?: "",
            societyId = arguments?.getString("societyId") ?: "",
            subscriptionId = arguments?.getString("subscriptionId") ?: "",
            date = arguments?.getString("date") ?: "",
            status = arguments?.getString("status") ?: "pending"
        )

        setupUI()
        setupButtons()
    }

    private fun setupUI() {
        // Display assignment details
        binding.tvChildName.text = assignment.childName
        binding.tvSocietyId.text = assignment.societyId
        binding.tvSubscriptionId.text = assignment.subscriptionId
        binding.tvDate.text = DateHelper.formatDateForDisplay(assignment.date)

        // Display current status
        updateStatusBadge(assignment.status)
        
        // Highlight current status button
        highlightCurrentStatusButton(assignment.status)
    }

    private fun setupButtons() {
        binding.btnFoodInProgress.setOnClickListener {
            updateStatus(HomemakerAssignment.STATUS_FOOD_IN_PROGRESS)
        }

        binding.btnFoodMakingCompleted.setOnClickListener {
            updateStatus(HomemakerAssignment.STATUS_FOOD_MAKING_COMPLETED)
        }

        binding.btnFoodDeliveryCompleted.setOnClickListener {
            updateStatus(HomemakerAssignment.STATUS_FOOD_DELIVERY_COMPLETED)
        }
    }

    private fun updateStatusBadge(status: String) {
        val statusBadge = HomemakerStatusHelper.getStatusBadge(status)
        binding.chipCurrentStatus.text = statusBadge.displayText
        binding.chipCurrentStatus.setChipBackgroundColorResource(android.R.color.transparent)
        binding.chipCurrentStatus.chipBackgroundColor = 
            android.content.res.ColorStateList.valueOf(statusBadge.color)
    }

    private fun highlightCurrentStatusButton(status: String) {
        // Reset all buttons
        binding.btnFoodInProgress.alpha = 0.5f
        binding.btnFoodMakingCompleted.alpha = 0.5f
        binding.btnFoodDeliveryCompleted.alpha = 0.5f

        // Highlight current status
        when (status) {
            HomemakerAssignment.STATUS_FOOD_IN_PROGRESS -> {
                binding.btnFoodInProgress.alpha = 1.0f
            }
            HomemakerAssignment.STATUS_FOOD_MAKING_COMPLETED -> {
                binding.btnFoodMakingCompleted.alpha = 1.0f
            }
            HomemakerAssignment.STATUS_FOOD_DELIVERY_COMPLETED,
            HomemakerAssignment.STATUS_PREPARED -> {
                binding.btnFoodDeliveryCompleted.alpha = 1.0f
            }
        }
    }

    private fun updateStatus(newStatus: String) {
        // Show loading
        setButtonsEnabled(false)

        lifecycleScope.launch {
            val result = repository.updateAssignmentStatus(
                homemakerUid,
                assignment.date,
                assignment.id,
                newStatus
            )

            result.onSuccess {
                assignment.status = newStatus
                updateStatusBadge(newStatus)
                highlightCurrentStatusButton(newStatus)
                
                Toast.makeText(
                    context,
                    R.string.status_updated_successfully,
                    Toast.LENGTH_SHORT
                ).show()

                // If completed, close the screen
                if (newStatus == HomemakerAssignment.STATUS_FOOD_DELIVERY_COMPLETED) {
                    findNavController().navigateUp()
                }
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    getString(R.string.error_updating_status, error.message),
                    Toast.LENGTH_SHORT
                ).show()
            }

            setButtonsEnabled(true)
        }
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnFoodInProgress.isEnabled = enabled
        binding.btnFoodMakingCompleted.isEnabled = enabled
        binding.btnFoodDeliveryCompleted.isEnabled = enabled
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
