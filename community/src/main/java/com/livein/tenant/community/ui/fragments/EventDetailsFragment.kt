package com.livein.tenant.community.ui.fragments

import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.transition.MaterialSharedAxis
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.databinding.FragmentEventDetailsBinding
import com.livein.tenant.community.ui.viewmodels.EventDetailsViewModel
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class EventDetailsFragment : Fragment() {

    private lateinit var binding: FragmentEventDetailsBinding
    private val viewModel: EventDetailsViewModel by viewModels()

    private lateinit var eventId: String
    private lateinit var societyId: String
    private lateinit var userId: String

    // Inquiry number from event details.
    private var inquireNumber: String = ""


    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentEventDetailsBinding.inflate(inflater, container, false)
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")
        eventId = SharedPrefManager.getString("eventId")
        if (eventId.isNotEmpty()) {
            viewModel.fetchEventDetails(societyId, eventId)
        } else {
            Toast.makeText(requireContext(), "Event ID not provided", Toast.LENGTH_SHORT).show()
        }
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.imgBackEventDetails.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
//        requireActivity().window?.statusBarColor = ContextCompat.getColor(requireContext(), R.color.black)
//        requireActivity().window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE

        binding.btnEventDetailsInquire.setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:$inquireNumber")
            }
            startActivity(intent)
        }

        // Observe event details from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.eventDetails.collectLatest { resource ->
                when (resource) {
                    is Resource.Loading -> { /* Optionally show a loading indicator */ }
                    is Resource.Success -> {
                        val event = resource.data
                        updateUI(event)
                    }
                    is Resource.Error -> {
                        Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun updateUI(event: Event) {
        binding.textEventDetailsTitle.text = event.title
        binding.textEventDetailsCapacity.text = "${event.attendees.size}/${event.capacity}"
        binding.textEventDetailsLocation.text = "${event.location} ${event.eventTime}"
        binding.textEventDetailsOrganizer.text = event.organizerName
        binding.textEventDetailsDetails.text = event.details
        inquireNumber = event.inquiryMobileNo

        Glide.with(this)
            .load(event.eventImg)
            .into(binding.imgEventDetailsDetails)

        // Setup chips for event tags.
        binding.chipGroupEventdetailsTags.removeAllViews()
        event.tags.forEach { tag ->
            val chip = Chip(requireContext()).apply {
                text = tag
                isCheckable = false
                chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.color_chip_events)
                setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.black))
                chipStrokeWidth = 2f
                chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.color_chip_events))
                chipIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_chip_event_tags)
                chipIconTint = ColorStateList.valueOf(android.graphics.Color.BLACK)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            binding.chipGroupEventdetailsTags.addView(chip)
        }

        // If the user is already an attendee, hide the "interested" button.
        if (event.attendees.contains(userId)) {
            binding.btnEventDetailsInterested.visibility = View.INVISIBLE
            binding.textAttendingEvent.visibility = View.VISIBLE
        } else {
            binding.btnEventDetailsInterested.visibility = View.VISIBLE
            binding.textAttendingEvent.visibility = View.INVISIBLE

            binding.btnEventDetailsInterested.setOnClickListener {
                viewModel.markInterested(societyId, eventId, userId) { result ->
                    when (result) {
                        is Resource.Success -> {
                            if (result.data) {
                                binding.btnEventDetailsInterested.visibility = View.INVISIBLE
                                binding.textAttendingEvent.visibility = View.VISIBLE
                                Toast.makeText(requireContext(), "Marked as interested!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(requireContext(), "Already marked as interested.", Toast.LENGTH_SHORT).show()
                            }
                        }
                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Failed: ${result.message}", Toast.LENGTH_SHORT).show()
                        }
                        else -> { /* No-op */ }
                    }
                }
            }
        }

        // Setup share button.
        binding.imgEventDetailsShare.setOnClickListener {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, """
                    Check out this event:
                    ${event.title}
                    Location: ${event.location}
                    Time: ${event.eventTime}
                    Organizer: ${event.organizerName}
                """.trimIndent())
            }
            startActivity(Intent.createChooser(shareIntent, "Share Event"))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        SharedPrefManager.remove("eventId")
    }

    companion object {
        fun newInstance(): EventDetailsFragment = EventDetailsFragment()
    }
}
