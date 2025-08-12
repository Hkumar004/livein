package com.livein.tenant.community.ui.fragments

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.transition.MaterialSharedAxis
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.databinding.FragmentAttendingEventsBinding
import com.livein.tenant.community.ui.viewmodels.AttendingEventsViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class AttendingEventsFragment : Fragment() {

    private var navigator: AppNavigator? = null
    private lateinit var binding: FragmentAttendingEventsBinding
    private lateinit var societyId: String
    private lateinit var userId: String

    // Use default ViewModel instantiation (no inline factory, matching Home module style)
    private val viewModel: AttendingEventsViewModel by viewModels()

    private lateinit var eventsAdapter: GenericAdapter<Event>

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): android.view.View {
        binding = FragmentAttendingEventsBinding.inflate(inflater, container, false)

        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")

        viewModel.fetchAttendingEvents(societyId, userId)

        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Back button navigation
        binding.imgBackAttendingEvents.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Observe the attending events flow
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.attendingEvents.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally, show a loading indicator
                        }
                        is Resource.Success -> {
                            val events = resource.data
                            if (events.isEmpty()) {
                                binding.imageView7.visibility = android.view.View.VISIBLE
                                binding.textView11.visibility = android.view.View.VISIBLE
                            } else {
                                binding.imageView7.visibility = android.view.View.GONE
                                binding.textView11.visibility = android.view.View.GONE
                                setupEventsRecyclerView()
                                eventsAdapter.data = events
                            }
                        }
                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Failed to load events: ${resource.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun setupEventsRecyclerView() {
        eventsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_event,
            onBind = { view, event, _ -> bindEvent(view, event) },
            onItemClick = { event ->
                SharedPrefManager.putString("eventId", event.id)
                navigator?.navigateTo(Destination.EventDetailsFragment)
            }
        )
        binding.rvEventsAttendingList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvEventsAttendingList.adapter = eventsAdapter
    }

    private fun bindEvent(view: android.view.View, event: Event) {
        val textEventTitle = view.findViewById<TextView>(R.id.text_event_title)
        val textEventLocation = view.findViewById<TextView>(R.id.text_event_location)
        val textEventTime = view.findViewById<TextView>(R.id.text_event_date)  // Assume this shows the event time
        val textEventCapacity = view.findViewById<TextView>(R.id.text_event_capacity)
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup_event)
        val imgEvent = view.findViewById<ImageView>(R.id.img_event)

        textEventTitle.text = event.title
        textEventLocation.text = event.location
        textEventTime.text = event.eventTime  // Adjust property name as needed
        val attendeesCount = event.attendees.size
        textEventCapacity.text = "$attendeesCount/${event.capacity} Attending"

        Glide.with(requireContext())
            .load(event.eventImg)
            .into(imgEvent)

        chipGroup.removeAllViews()
        event.tags.forEach { tag ->
            val chip = Chip(requireContext()).apply {
                text = tag
                isCheckable = false
                chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.color_chip_events)
                setTextColor(ContextCompat.getColorStateList(requireContext(), R.color.black))
                chipStrokeWidth = 2f
                chipStrokeColor = android.content.res.ColorStateList.valueOf(ContextCompat.getColor(requireContext(), R.color.color_chip_events))
                chipIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_chip_event_tags)
                chipIconTint = android.content.res.ColorStateList.valueOf(android.graphics.Color.BLACK)
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            chipGroup.addView(chip)
        }
    }

    companion object {
        fun newInstance(): AttendingEventsFragment = AttendingEventsFragment()
    }
}
