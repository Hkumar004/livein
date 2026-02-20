package com.livein.tenant.delivery_partner.ui

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.delivery_partner.R
import com.livein.tenant.delivery_partner.databinding.FragmentDeliveryDetailBinding
import com.livein.tenant.delivery_partner.repository.DeliveryRepository
import kotlinx.coroutines.launch

class DeliveryDetailFragment : Fragment() {

    private var _binding: FragmentDeliveryDetailBinding? = null
    private val binding
        get() = _binding!!

    private val repository = DeliveryRepository()

    private lateinit var assignmentId: String
    private lateinit var childName: String
    private lateinit var societyId: String
    private lateinit var subscriptionId: String
    private lateinit var date: String
    private lateinit var initialStatus: String
    private var cancellationReason: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            assignmentId = it.getString("assignmentId") ?: ""
            childName = it.getString("childName") ?: ""
            societyId = it.getString("societyId") ?: ""
            subscriptionId = it.getString("subscriptionId") ?: ""
            date = it.getString("date") ?: ""
            initialStatus = it.getString("status") ?: "pending"
            cancellationReason = it.getString("cancellationReason")
        }
    }

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeliveryDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        displayDetails()
        setupListeners()
    }

    private fun displayDetails() {
        binding.tvChildName.text = childName
        binding.tvSocietyId.text = societyId
        binding.tvSubscriptionId.text = subscriptionId
        binding.tvDate.text = date

        updateStatusUI(initialStatus)
    }

    private fun updateStatusUI(status: String) {
        binding.chipCurrentStatus.text = getStatusDisplayText(status)
        binding.chipCurrentStatus.chipBackgroundColor =
                ColorStateList.valueOf(getStatusColor(status))

        // Show/hide buttons based on status
        // Reset visibility
        binding.tvUpdateStatusLabel.visibility = View.GONE
        binding.btnTakenFromHomemaker.visibility = View.GONE
        binding.btnDeliveredToChild.visibility = View.GONE
        binding.btnCancelDelivery.visibility = View.GONE

        when (status) {
            "pending" -> {
                binding.tvUpdateStatusLabel.visibility = View.VISIBLE
                binding.btnTakenFromHomemaker.visibility = View.VISIBLE
                binding.btnCancelDelivery.visibility = View.VISIBLE
            }
            "taken_from_homemaker" -> {
                binding.tvUpdateStatusLabel.visibility = View.VISIBLE
                binding.btnDeliveredToChild.visibility = View.VISIBLE
                binding.btnCancelDelivery.visibility = View.VISIBLE
            }
        // For delivered or cancelled, buttons remain hidden
        }

        if (cancellationReason != null) {
            binding.cardCancellationReason.visibility = View.VISIBLE
            binding.tvCancellationReason.text = cancellationReason
        } else {
            binding.cardCancellationReason.visibility = View.GONE
        }
    }

    private fun getStatusDisplayText(status: String): String {
        return when (status) {
            "taken_from_homemaker" -> getString(R.string.status_taken_from_hm)
            "delivered_to_child", "delivered" -> getString(R.string.status_delivered)
            "cancelled" -> getString(R.string.status_cancelled)
            else -> getString(R.string.status_pending)
        }
    }

    private fun getStatusColor(status: String): Int {
        return when (status) {
            "delivered_to_child", "delivered" ->
                    ContextCompat.getColor(requireContext(), R.color.status_delivered)
            "cancelled" -> ContextCompat.getColor(requireContext(), R.color.status_cancelled)
            else -> ContextCompat.getColor(requireContext(), R.color.status_pending)
        }
    }

    private fun setupListeners() {
        binding.btnTakenFromHomemaker.setOnClickListener { updateStatus("taken_from_homemaker") }

        binding.btnDeliveredToChild.setOnClickListener { updateStatus("delivered_to_child") }

        binding.btnCancelDelivery.setOnClickListener { showCancellationDialog() }
    }

    private fun showCancellationDialog() {
        val editText = EditText(requireContext())
        editText.hint = "Reason for cancelling delivery"

        AlertDialog.Builder(requireContext())
                .setTitle("Cancel Delivery")
                .setView(editText)
                .setPositiveButton("Submit") { _, _ ->
                    val reason = editText.text.toString()
                    if (reason.isNotBlank()) {
                        updateStatus("cancelled", reason)
                    } else {
                        Toast.makeText(
                                        requireContext(),
                                        "Please provide a reason",
                                        Toast.LENGTH_SHORT
                                )
                                .show()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
    }

    private fun updateStatus(status: String, reason: String? = null) {
        val userId = SharedPrefManager.getString(SharedPrefManager.KEY_USER_ID)
        if (userId.isEmpty()) return

        lifecycleScope.launch {
            val success = repository.updateStatus(userId, date, assignmentId, status, reason)
            if (success) {
                Toast.makeText(
                                requireContext(),
                                R.string.status_updated_successfully,
                                Toast.LENGTH_SHORT
                        )
                        .show()
                if (status == "delivered_to_child" || status == "delivered" || status == "cancelled"
                ) {
                    findNavController().popBackStack()
                } else {
                    updateStatusUI(status)
                }
            } else {
                Toast.makeText(requireContext(), R.string.error_updating_status, Toast.LENGTH_SHORT)
                        .show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
