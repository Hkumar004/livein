package com.livein.tenant.community.ui.fragments

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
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
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.community.data.model.Meeting
import com.livein.tenant.community.databinding.FragmentCommunityTabBinding
import com.livein.tenant.community.ui.viewmodels.CommunityTabViewModel
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.DateAndTimeUtils
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch


class CommunityTabFragment : Fragment() {

    private lateinit var binding: FragmentCommunityTabBinding
    private var navigator: AppNavigator? = null
    private lateinit var societyId: String
    private lateinit var snapHelperMeetings: PagerSnapHelper
    private lateinit var snapHelperEvents: PagerSnapHelper


    // Use the default delegate (no inline factory)
    private val viewModel: CommunityTabViewModel by viewModels()


    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentCommunityTabBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")


        // Trigger data fetching via the ViewModel


        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)


        // Fetch data via ViewModel
        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()) {
            viewModel.fetchMeetings(societyId)
            viewModel.fetchEvents(societyId)
        } else {
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

        startPostponedEnterTransition()

        // Observe meetings
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.meetings.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> { /* Optionally show loading state */
                        }

                        is Resource.Success -> {
                            setupMeetingsRecyclerView(resource.data)
                        }

                        is Resource.Error -> {
                            Toast.makeText(
                                requireContext(),
                                "Error: ${resource.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }

        // Observe events
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> { /* Optionally show loading state */
                        }

                        is Resource.Success -> {
                            setupEventsRecyclerView(resource.data)
                        }

                        is Resource.Error -> {
                            Toast.makeText(
                                requireContext(),
                                "Error: ${resource.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.attendanceStatus.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optional: Show loading indicator
                        }
                        is Resource.Success -> {
                            if (resource.data) {

                            }
                        }
                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Failed to update attendance: ${resource.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }

        // Navigation actions


        binding.cardView6.setOnClickListener { navigator?.navigateTo(Destination.HelpDeskFragment) }
        binding.cardView7.setOnClickListener { navigator?.navigateTo(Destination.DailyHelpFragment) }
        binding.cardView8.setOnClickListener { navigator?.navigateTo(Destination.VehiclesParkedFragment) }
        binding.cardView66.setOnClickListener { navigator?.navigateTo(Destination.SocietyResidentsFragment) }
        binding.cardView77.setOnClickListener { navigator?.navigateTo(Destination.LocalDirectoryFragment) }
        binding.cardView88.setOnClickListener { navigator?.navigateTo(Destination.EmergencyNumbersFragment) }
        
        // Quick Access buttons
        binding.cardBookings.setOnClickListener { navigator?.navigateTo(Destination.BookingsFragment) }
        binding.cardPolls.setOnClickListener { navigator?.navigateTo(Destination.PollsFragment) }
    }

    private fun setupMeetingsRecyclerView(meetings: List<Meeting>) {


        val safeContext = context ?: return
        val adapter = GenericAdapter<Meeting>(
            context = safeContext,
            layoutResId = R.layout.item_rv_meeting,
            onBind = { view, meeting, _ -> bindMeeting(view, meeting) },
            onItemClick = {
            }
        )
        adapter.data = meetings
        binding.rvSocietyMeetings.apply {
            layoutManager = LinearLayoutManager(safeContext, LinearLayoutManager.HORIZONTAL, false)
            this.adapter = adapter
        }
        if (binding.rvSocietyMeetings.onFlingListener == null){
            snapHelperMeetings = PagerSnapHelper()
            snapHelperMeetings.attachToRecyclerView(binding.rvSocietyMeetings)
        }
        binding.dotIndicatorSocietyMeetings.setupDots(meetings.size)

        // Update dots as the RecyclerView scrolls
        binding.rvSocietyMeetings.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                val visiblePosition = layoutManager.findFirstVisibleItemPosition()
                binding.dotIndicatorSocietyMeetings.updateSelectedDot(visiblePosition)
            }
        })
    }

    private fun setupEventsRecyclerView(events: List<Event>) {
        val safeContext = context ?: return
        val adapter = GenericAdapter<Event>(
            context = safeContext,
            layoutResId = R.layout.item_rv_event,
            onBind = { view, event, _ ->
                bindEvent(view, event)
            },
            onItemClick = { event ->
                SharedPrefManager.putString("eventId", event.id)
                navigator?.navigateTo(Destination.EventDetailsFragment)
            }
        )
        adapter.data = events
        binding.rvEventsList.apply {
            layoutManager = LinearLayoutManager(safeContext, LinearLayoutManager.HORIZONTAL, false)
            this.adapter = adapter
        }
        if (binding.rvEventsList.onFlingListener == null){
            snapHelperEvents = PagerSnapHelper()
            snapHelperEvents.attachToRecyclerView(binding.rvEventsList)
        }
        binding.dotIndicatorEvents.setupDots(events.size)

        // Update dots as the RecyclerView scrolls
        binding.rvEventsList.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                val visiblePosition = layoutManager.findFirstVisibleItemPosition()
                binding.dotIndicatorEvents.updateSelectedDot(visiblePosition)
            }
        })
    }

    private fun bindMeeting(view: View, meeting: Meeting) {

        view.findViewById<TextView>(R.id.text_meeting_title).text = meeting.title
        view.findViewById<TextView>(R.id.text_meeting_date).text =
            DateAndTimeUtils.formatDayMonth(meeting.date)
        view.findViewById<TextView>(R.id.text_meeting_time).text = meeting.time
        view.findViewById<TextView>(R.id.text_meeting_location).text = meeting.location
        view.findViewById<TextView>(R.id.text_meeting_attendees).text =
            "${meeting.attendees.size} Attending"
        view.findViewById<MaterialCardView>(R.id.card_society_meetings).setOnClickListener {

            val clipboardManager =
                requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipData = ClipData.newPlainText("Meeting location", meeting.location)
            clipboardManager.setPrimaryClip(clipData)
            Snackbar.make(binding.root, "Location copied to clipboard", Snackbar.LENGTH_SHORT).show()
        }

        val textAttending = view.findViewById<TextView>(R.id.text_attend)
        val imgAttending = view.findViewById<ImageView>(R.id.img_attending)
        val currentUserUid = FirebaseAuth.getInstance().currentUser?.uid

        if (currentUserUid != null && meeting.attendees.contains(currentUserUid)) {
            textAttending.visibility = View.GONE
            imgAttending.visibility = View.VISIBLE
        } else {
            textAttending.visibility = View.VISIBLE
            imgAttending.visibility = View.GONE
            view.findViewById<View>(R.id.card_interested_meeting).setOnClickListener {
                markAttendance(meeting)
            }
        }
    }

    private fun bindEvent(view: View, event: Event) {
        view.findViewById<TextView>(R.id.text_event_title).text = event.title
        view.findViewById<TextView>(R.id.text_event_location).text = event.location
        view.findViewById<TextView>(R.id.text_event_date).text = event.eventDate
        val attendeesCount = event.attendees.size
        view.findViewById<TextView>(R.id.text_event_capacity).text =
            "$attendeesCount/${event.capacity} Attending"
        Glide.with(requireContext()).load(event.eventImg).into(view.findViewById(R.id.img_event))

        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup_event)
        chipGroup.removeAllViews()
        event.tags.forEach { tag ->
            val chip = Chip(requireContext()).apply {
                text = tag
                isCheckable = false
                chipCornerRadius = 10f
                chipBackgroundColor = ContextCompat.getColorStateList(
                    requireContext(),
                    R.color.event_secondary_action_color
                )
                setTextColor(
                    ContextCompat.getColorStateList(
                        requireContext(),
                        R.color.event_primary_action_color
                    )
                )
                chipStrokeWidth = 2f
                chipStrokeColor =
                    ContextCompat.getColorStateList(requireContext(), R.color.color_chip_events)
                chipIcon =
                    ContextCompat.getDrawable(requireContext(), R.drawable.ic_chip_event_tags)
                chipIconTint = ContextCompat.getColorStateList(
                    requireContext(),
                    R.color.event_primary_action_color
                )
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            chipGroup.addView(chip)
        }
    }

    // Stub: Ideally, update attendance via the ViewModel.
    private fun markAttendance(meeting: Meeting) {
        val currentUserUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        viewModel.toggleMeetingAttendance(societyId, meeting.id, currentUserUid)
    }

    companion object {
        fun newInstance() = CommunityTabFragment()
    }
}
