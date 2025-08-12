package com.livein.tenant

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Resources
import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.bookings.ui.fragments.DateValidatorExcluding
import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.community.data.model.Event
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.databinding.FragmentSearchResultBinding
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.data.model.PollOption
import com.livein.tenant.polls.databinding.ItemRvPollBinding
import org.imaginativeworld.whynotimagecarousel.ImageCarousel
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem
import java.text.ParseException
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale


class SearchResultFragment : Fragment() {

    private lateinit var binding: FragmentSearchResultBinding
    private var navigator: AppNavigator? = null

    // Keep the original (unfiltered) lists in properties
    private var eventsList: List<Event> = emptyList()
    private var facilitiesList: List<Facility> = emptyList()
    private var pollsList: List<Poll> = emptyList()
    private var postsList: List<Post> = emptyList()

    // Adapter references so we can update their data on filtering
    private lateinit var eventsAdapter: GenericAdapter<Event>
    private lateinit var facilitiesAdapter: GenericAdapter<Facility>
    private lateinit var pollsAdapter: GenericAdapter<Poll>
    private lateinit var postsAdapter: GenericAdapter<Post>

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement Navigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentSearchResultBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Once the view is created, set focus, listeners, and load your data
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.textEvents.visibility = View.GONE
        binding.rvSearchEventsList.visibility = View.GONE
        binding.textFacilities.visibility = View.GONE
        binding.rvSearchFacilitiesList.visibility = View.GONE
        binding.textPolls.visibility = View.GONE
        binding.rvSearchPollsList.visibility = View.GONE
        binding.textPosts.visibility = View.GONE
        binding.rvSearchPostsList.visibility = View.GONE

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")

        // Give focus to the search field
        binding.nestedScrollViewSearchResults.isNestedScrollingEnabled = false
        binding.editTextSearchQuery.requestFocus()


        binding.imageView16.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Listen for text changes to filter the lists on every letter typed
        binding.editTextSearchQuery.addTextChangedListener { editable ->
            filterResults(editable.toString())
        }

        // Set up the ChipGroup to show/hide sections based on which chip is selected.
        // (The chip IDs come from your layout: chip_all, chip_events, etc.)
        binding.chipGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.chip_all -> showAllSections()
                R.id.chip_events -> showOnlyEventsSection()
                R.id.chip_facilities -> showOnlyFacilitiesSection()
                R.id.chip_polls -> showOnlyPollsSection()
                R.id.chip_posts -> showOnlyPostsSection()
            }
        }
        // Ensure the "All" chip is checked by default:
        binding.chipAll.isChecked = true

        // Initialize RecyclerViews (using vertical LinearLayoutManagers)
        setupEventsRecyclerView(emptyList())
        setupFacilitiesRecyclerView(emptyList())
        setupPollsRecyclerView(emptyList())
        setupPostsRecyclerView(emptyList())

        // Fetch data from Firebase for each section
        fetchEvents()
        fetchFacilities()
        fetchPolls()
        fetchPosts()
    }

    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––
    // Section Visibility Helpers
    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––
    private fun showAllSections() {
        binding.textEvents.visibility = View.VISIBLE
        binding.rvSearchEventsList.visibility = View.VISIBLE
        binding.textFacilities.visibility = View.VISIBLE
        binding.rvSearchFacilitiesList.visibility = View.VISIBLE
        binding.textPolls.visibility = View.VISIBLE
        binding.rvSearchPollsList.visibility = View.VISIBLE
        binding.textPosts.visibility = View.VISIBLE
        binding.rvSearchPostsList.visibility = View.VISIBLE
    }

    private fun showOnlyEventsSection() {
        binding.textEvents.visibility = View.VISIBLE
        binding.rvSearchEventsList.visibility = View.VISIBLE

        binding.textFacilities.visibility = View.GONE
        binding.rvSearchFacilitiesList.visibility = View.GONE
        binding.textPolls.visibility = View.GONE
        binding.rvSearchPollsList.visibility = View.GONE
        binding.textPosts.visibility = View.GONE
        binding.rvSearchPostsList.visibility = View.GONE
    }

    private fun showOnlyFacilitiesSection() {
        binding.textFacilities.visibility = View.VISIBLE
        binding.rvSearchFacilitiesList.visibility = View.VISIBLE

        binding.textEvents.visibility = View.GONE
        binding.rvSearchEventsList.visibility = View.GONE
        binding.textPolls.visibility = View.GONE
        binding.rvSearchPollsList.visibility = View.GONE
        binding.textPosts.visibility = View.GONE
        binding.rvSearchPostsList.visibility = View.GONE
    }

    private fun showOnlyPollsSection() {
        binding.textPolls.visibility = View.VISIBLE
        binding.rvSearchPollsList.visibility = View.VISIBLE

        binding.textEvents.visibility = View.GONE
        binding.rvSearchEventsList.visibility = View.GONE
        binding.textFacilities.visibility = View.GONE
        binding.rvSearchFacilitiesList.visibility = View.GONE
        binding.textPosts.visibility = View.GONE
        binding.rvSearchPostsList.visibility = View.GONE
    }

    private fun showOnlyPostsSection() {
        binding.textPosts.visibility = View.VISIBLE
        binding.rvSearchPostsList.visibility = View.VISIBLE

        binding.textEvents.visibility = View.GONE
        binding.rvSearchEventsList.visibility = View.GONE
        binding.textFacilities.visibility = View.GONE
        binding.rvSearchFacilitiesList.visibility = View.GONE
        binding.textPolls.visibility = View.GONE
        binding.rvSearchPollsList.visibility = View.GONE
    }

    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––
    // Filtering: Update each adapter’s data based on the search query.
    // You can adjust the filter logic based on which fields you want to match.
    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––
    private fun filterResults(query: String) {
        val lowerQuery = query.lowercase(Locale.getDefault())

        val filteredEvents = if (query.isEmpty()) {
            eventsList
        } else {
            eventsList.filter { it.title.lowercase(Locale.getDefault()).contains(lowerQuery) }
        }
        if (filteredEvents.isEmpty() || query.isEmpty()){
            binding.textEvents.visibility = View.GONE
            binding.rvSearchEventsList.visibility = View.GONE
        }else {
            binding.textEvents.visibility = View.VISIBLE
            binding.rvSearchEventsList.visibility = View.VISIBLE
            eventsAdapter.data = filteredEvents
        }


        val filteredFacilities = if (query.isEmpty()) {
            facilitiesList
        } else {
            facilitiesList.filter {
                it.name.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                        it.location.lowercase(Locale.getDefault()).contains(lowerQuery)
            }
        }
        if (filteredFacilities.isEmpty() || query.isEmpty()){
            binding.textFacilities.visibility = View.GONE
            binding.rvSearchFacilitiesList.visibility = View.GONE
        }else {
            binding.textFacilities.visibility = View.VISIBLE
            binding.rvSearchFacilitiesList.visibility = View.VISIBLE
            facilitiesAdapter.data = filteredFacilities
        }


        val filteredPolls = if (query.isEmpty()) {
            pollsList
        } else {
            pollsList.filter {
                it.title.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                        it.userName.lowercase(Locale.getDefault()).contains(lowerQuery)
            }
        }
        if (filteredPolls.isEmpty() || query.isEmpty()){
            binding.textPolls.visibility = View.GONE
            binding.rvSearchPollsList.visibility = View.GONE
        }else {
            binding.textPolls.visibility = View.VISIBLE
            binding.rvSearchPollsList.visibility = View.VISIBLE
            pollsAdapter.data = filteredPolls
        }


        val filteredPosts = if (query.isEmpty()) {
            postsList
        } else {
            postsList.filter {
                it.name.lowercase(Locale.getDefault()).contains(lowerQuery) ||
                        it.description.lowercase(Locale.getDefault()).contains(lowerQuery)
            }
        }
        if (filteredPolls.isEmpty() || query.isEmpty()){
            binding.textPosts.visibility = View.GONE
            binding.rvSearchPostsList.visibility = View.GONE
        }else {
            binding.textPosts.visibility = View.VISIBLE
            binding.rvSearchPostsList.visibility = View.VISIBLE
            postsAdapter.data = filteredPosts
        }

    }

    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––
    // FETCHING & SETTING UP RECYCLERVIEWS
    // (Below, the fetch methods use your Firebase code examples, modified to use view binding.)
    //––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––––

    private fun fetchEvents() {
        val databaseReference =
            FirebaseDatabase.getInstance().getReference("events").child(societyId)
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val events = mutableListOf<Event>()
                snapshot.children.forEach { data ->
                    data.getValue(Event::class.java)?.let { event ->
                        val eventId = data.key ?: ""
                        events.add(event.copy(id = eventId))
                    }
                }
                eventsList = events // Save the unfiltered list
//                eventsAdapter.data = events
                // Apply any current search query to update the displayed list
                filterResults(binding.editTextSearchQuery.text.toString())
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(
                    context,
                    "Failed to load events: ${error.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })
    }

    private fun setupEventsRecyclerView(events: List<Event>) {
        eventsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = com.livein.tenant.community.R.layout.item_rv_event,
            onBind = { view, event, _ ->
                val textEventTitle = view.findViewById<TextView>(com.livein.tenant.community.R.id.text_event_title)
                val textEventLocation = view.findViewById<TextView>(com.livein.tenant.community.R.id.text_event_location)
                val textEventDate = view.findViewById<TextView>(com.livein.tenant.community.R.id.text_event_date)
                val textEventCapacity = view.findViewById<TextView>(com.livein.tenant.community.R.id.text_event_capacity)
                val chipGroup = view.findViewById<ChipGroup>(com.livein.tenant.community.R.id.chipGroup_event)
                val imgEvent = view.findViewById<ImageView>(com.livein.tenant.community.R.id.img_event)

                // Bind data
                textEventTitle.text = event.title
                textEventLocation.text = event.location
                textEventDate.text = event.eventDate
                val attendeesCount = event.attendees.size
                textEventCapacity.text = "$attendeesCount/${event.capacity} Attending"

                // Load image
                Glide.with(requireContext())
                    .load(event.eventImg)
                    .into(imgEvent)

                // Dynamically add chips
                chipGroup.removeAllViews()
                event.tags.forEach { tag ->
                    val chip = Chip(requireContext()).apply {
                        text = tag
                        isCheckable = false
                        chipCornerRadius = 10f
                        chipBackgroundColor = ContextCompat.getColorStateList(
                            requireContext(),
                            com.livein.tenant.community.R.color.event_secondary_action_color
                        )
                        setTextColor(
                            ContextCompat.getColorStateList(
                                requireContext(),
                                com.livein.tenant.community.R.color.event_primary_action_color
                            )
                        )
                        chipStrokeWidth = 2f
                        chipStrokeColor = ColorStateList.valueOf(
                            ContextCompat.getColor(
                                requireContext(),
                                com.livein.tenant.community.R.color.color_chip_events
                            )
                        )
                        chipIcon = ContextCompat.getDrawable(
                            requireContext(),
                            com.livein.tenant.community.R.drawable.ic_chip_event_tags
                        ) // Replace with your desired icon
                        chipIconTint = ContextCompat.getColorStateList(
                            requireContext(),
                            com.livein.tenant.community.R.color.event_primary_action_color
                        )

                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                    }
                    chipGroup.addView(chip)
                }

                // Extension function to convert dp to px
                fun Float.dpToPx(): Float =
                    this * Resources.getSystem().displayMetrics.density + 0.5f

            },
            onItemClick = { position ->


                SharedPrefManager.putString("eventId", position.id)
                navigator?.navigateTo(Destination.EventDetailsFragment)

            }
        )
        binding.rvSearchEventsList.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.rvSearchEventsList.adapter = eventsAdapter
        eventsAdapter.data = events
    }

    private fun fetchFacilities() {
        val databaseReference = FirebaseDatabase.getInstance().getReference("facilities").child(societyId)
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val facilities = mutableListOf<Facility>()
                for (facilitySnapshot in snapshot.children) {
                    val facilityId = facilitySnapshot.key ?: continue
                    val facility = facilitySnapshot.getValue(Facility::class.java)
                    if (facility != null) {
                        facilities.add(facility.copy(facilityId = facilityId))
                    }
                }
                facilitiesList = facilities
//                facilitiesAdapter.data = facilities
                filterResults(binding.editTextSearchQuery.text.toString())
            }
            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(requireContext(), "Error: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupFacilitiesRecyclerView(facilities: List<Facility>) {
        facilitiesAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = com.livein.tenant.bookings.R.layout.item_facility_booking,
            onBind = { view, facility, _ ->
                val facilityName = view.findViewById<TextView>(com.livein.tenant.bookings.R.id.text_facility_name)
                val facilityLocation = view.findViewById<TextView>(com.livein.tenant.bookings.R.id.text_facility_location)
                val facilityRate = view.findViewById<TextView>(com.livein.tenant.bookings.R.id.textView3)
                val carousel = view.findViewById<ImageCarousel>(com.livein.tenant.bookings.R.id.carousel_facility)
                val bookButton = view.findViewById<Button>(com.livein.tenant.bookings.R.id.button)

                // Bind facility data
                facilityName.text = facility.name
                facilityLocation.text = facility.location
                facilityRate.text = " ₹${facility.rate} / day"

                // Setup carousel
                carousel.registerLifecycle(viewLifecycleOwner.lifecycle)
                val carouselItems = facility.images.map { imageUrl ->
                    CarouselItem(imageUrl = imageUrl)
                }
                carousel.setData(carouselItems)

                // Handle button click
                bookButton.setOnClickListener {
                    showDatePicker(facility)
                }
            }
        )
        binding.rvSearchFacilitiesList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchFacilitiesList.adapter = facilitiesAdapter
        facilitiesAdapter.data = facilities
    }


    private fun showDatePicker(facility: Facility) {
        val databaseReference = FirebaseDatabase.getInstance().getReference("facilities")
            .child(facility.facilityId)
            .child("bookings")

        databaseReference.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val unavailableDates = mutableSetOf<Long>()

                // Traverse through the nested bookings to collect dates
                for (userSnapshot in snapshot.children) { // Iterate over user IDs
                    for (bookingSnapshot in userSnapshot.children) { // Iterate over bookings
                        val dateStr = bookingSnapshot.child("date").value as? String
                        val status = bookingSnapshot.child("status").value as? String
                        if (!dateStr.isNullOrEmpty() && status == "booked") {
                            val date = LocalDate.parse(dateStr, DateTimeFormatter.ISO_DATE)
                            unavailableDates.add(date.toEpochDay())
                        }
                    }
                }

                // Configure the date picker with constraints
                val today = LocalDate.now()
                val constraintsBuilder = CalendarConstraints.Builder()
                    .setValidator(DateValidatorExcluding(unavailableDates, today.toEpochDay()))

                val datePicker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText("Select Booking Date")
                    .setCalendarConstraints(constraintsBuilder.build())
                    .build()

                datePicker.addOnPositiveButtonClickListener { selection ->
                    val selectedDate = Instant.ofEpochMilli(selection).atZone(ZoneId.systemDefault()).toLocalDate()
                    saveBooking(facility, selectedDate)
                }

                datePicker.show(parentFragmentManager, "date_picker")
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(requireContext(), "Failed to fetch bookings: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun saveBooking(facility: Facility, selectedDate: LocalDate) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val databaseReference = FirebaseDatabase.getInstance().getReference("facilities").child(societyId)
            .child(facility.facilityId)
            .child("bookings")
            .child(userId).push()

        val bookingData = mapOf(
            "date" to selectedDate.toString(),
            "status" to "booked"
        )

        databaseReference.setValue(bookingData)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Booking successful for ${facility.name} on $selectedDate", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { error ->
                Toast.makeText(requireContext(), "Booking failed: ${error.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun fetchPolls() {
        val databaseReference = FirebaseDatabase.getInstance().getReference("polls").child(societyId)
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val polls = mutableListOf<Poll>()
                snapshot.children.forEach { data ->
                    val pollId = data.key ?: return@forEach
                    val pollTitle = data.child("title").getValue(String::class.java) ?: ""
                    val pollUserName = data.child("userName").getValue(String::class.java) ?: ""
                    val pollPublishDate = data.child("publishDate").getValue(String::class.java) ?: ""
                    val pollPublishTime = data.child("publishTime").getValue(String::class.java) ?: ""
                    val pollEndDate = data.child("endDate").getValue(String::class.java) ?: ""
                    val pollEndTime = data.child("endTime").getValue(String::class.java) ?: ""

                    val optionsSnapshot = data.child("options")
                    val options = optionsSnapshot.children.associate { optionData ->
                        val optionId = optionData.key ?: ""
                        val option = optionData.getValue(PollOption::class.java)?.copy(id = optionId)
                        optionId to option!!
                    }

                    polls.add(
                        Poll(
                            id = pollId,
                            title = pollTitle,
                            userName = pollUserName,
                            publishDate = pollPublishDate,
                            publishTime = pollPublishTime,
                            endDate = pollEndDate,
                            endTime = pollEndTime,
                            options = options
                        )
                    )
                }
                pollsList = polls
//                pollsAdapter.data = polls
                filterResults(binding.editTextSearchQuery.text.toString())
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(context, "Failed to load polls: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupPollsRecyclerView(polls: List<Poll>) {
        pollsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = com.livein.tenant.polls.R.layout.item_rv_poll,
            onBind = { view, poll, _ ->
                val userId = FirebaseAuth.getInstance().currentUser?.uid!!
                bindPoll(view, poll,userId)
            },
            onItemClick = { poll ->
                // Handle poll item click
            }
        )
        binding.rvSearchPollsList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchPollsList.adapter = pollsAdapter
        pollsAdapter.data = polls
    }

    private fun bindPoll(view: View, poll: Poll, userUuid: String) {
        val binding = ItemRvPollBinding.bind(view)
        with(binding) {
            textQuestion.text = poll.title
            textPersonname.text = poll.userName
            textUploadTime.text = getRelativeTime(poll.publishDate, poll.publishTime)
            textTimeLeft.text = "Ends ${getRelativeTime(poll.endDate, poll.endTime)}"
            textInitialLettersPoll.text = poll.userName.split(" ").joinToString("") { it.first().uppercase() }

            // Map option IDs to UI elements
            val optionViews = mapOf(
                "option_1" to Triple(textOption1, textPercentageOption1, cardDynamicOption1),
                "option_2" to Triple(textOption2, textPercentageOption2, cardDynamicOption2),
                "option_3" to Triple(textOption3, textPercentageOption3, cardDynamicOption3),
                "option_4" to Triple(textOption4, textPercentageOption4, cardDynamicOption4)
            )

            // Map option IDs to card click listeners
            val cardViews = mapOf(
                "option_1" to cardOption1,
                "option_2" to cardOption2,
                "option_3" to cardOption3,
                "option_4" to cardOption4
            )

            // Populate options dynamically
            poll.options.forEach { (optionId, option) ->
                val (textView, percentageView, dynamicCard) = optionViews[optionId] ?: return@forEach
                textView.text = option.text
                val totalUniqueUsers = poll.options.values.flatMap { it.selected_users.keys }.toSet().size.toDouble()
                val percentage = if (totalUniqueUsers > 0) {
                    (option.selected_users.size / totalUniqueUsers * 100).toInt()
                } else {
                    0
                }
                percentageView.text = "$percentage%"
                adjustCardWidth(dynamicCard, percentage)
            }

            // Highlight the user's selected option
            val userSelectedOptionId = poll.options.entries.find { (_, option) ->
                option.selected_users.containsKey(userUuid)
            }?.key

            // Handle selection states
            optionViews.forEach { (optionId, _) ->
                val visibility = if (optionId == userSelectedOptionId) View.VISIBLE else View.GONE
                when (optionId) {
                    "option_1" -> imageView31.visibility = visibility
                    "option_2" -> imageView32.visibility = visibility
                    "option_3" -> imageView33.visibility = visibility
                    "option_4" -> imageView34.visibility = visibility
                }
            }

            // Set card clickability
            if (userSelectedOptionId == null) {
                cardViews.values.forEach { it.isClickable = true }
            } else {
                cardViews.values.forEach { it.isClickable = false }
            }

            // Handle option clicks
            cardViews.forEach { (optionId, cardView) ->
                cardView.setOnClickListener { handleOptionClick(binding, poll, optionId) }
            }
        }
    }





    private fun adjustCardWidth(card: View, percentage: Int) {
        val layoutParams = card.layoutParams as ConstraintLayout.LayoutParams
        val startPercentage = layoutParams.matchConstraintPercentWidth
        val endPercentage = if (percentage != 0) percentage / 100f else 0.01f

        if (startPercentage != endPercentage) {
            val animator = ValueAnimator.ofFloat(startPercentage, endPercentage).apply {
                duration = 300L // Animation duration in milliseconds
                addUpdateListener { animation ->
                    val animatedValue = animation.animatedValue as Float
                    layoutParams.matchConstraintPercentWidth = animatedValue
                    card.layoutParams = layoutParams
                }
                start()
            }
        }
    }



    private fun handleOptionClick(binding: ItemRvPollBinding, poll: Poll, optionKey: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val pollId = poll.id ?: return
        val databaseReference = FirebaseDatabase.getInstance().getReference("polls/$societyId/$pollId/options")

        databaseReference.get().addOnSuccessListener { snapshot ->
            snapshot.children.forEach { optionSnapshot ->
                val key = optionSnapshot.key
                val selectedUsersRef = optionSnapshot.child("selected_users").ref

                if (key == optionKey) {
                    // Add user to the newly selected option
                    selectedUsersRef.child(userId).setValue(userId)
                } else {
                    // Remove user from all other options
                    selectedUsersRef.child(userId).removeValue()
                }
            }

            // Update UI immediately
            with(binding) {
                // Hide all selected indicators
                imageView31.visibility = View.INVISIBLE
                imageView32.visibility = View.INVISIBLE
                imageView33.visibility = View.INVISIBLE
                imageView34.visibility = View.INVISIBLE

                // Show the selected indicator for the current option
                when (optionKey) {
                    "option_1" -> imageView31.visibility = View.VISIBLE
                    "option_2" -> imageView32.visibility = View.VISIBLE
                    "option_3" -> imageView33.visibility = View.VISIBLE
                    "option_4" -> imageView34.visibility = View.VISIBLE
                }
            }

//            Toast.makeText(context, "Your selection has been updated!", Toast.LENGTH_SHORT).show()
        }.addOnFailureListener {
            Toast.makeText(context, "Failed to update selection: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }





    private fun getRelativeTime(date: String, time: String): String {
        // Use the correct date and time format for parsing
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        return try {
            // Parse the combined date and time
            val inputDate = formatter.parse("$date $time")
            if (inputDate != null) {
                // Calculate the difference between the current time and the input date
                val now = System.currentTimeMillis()
                val difference = inputDate.time - now

                // Determine whether it's a past or future date
                if (difference < 0) {
                    // Past date: calculate time elapsed
                    DateUtils.getRelativeTimeSpanString(
                        inputDate.time,
                        now,
                        DateUtils.MINUTE_IN_MILLIS
                    ).toString()
                } else {
                    // Future date: calculate time remaining
                    val remaining = DateUtils.getRelativeTimeSpanString(
                        inputDate.time,
                        now,
                        DateUtils.MINUTE_IN_MILLIS,
                        DateUtils.FORMAT_ABBREV_RELATIVE
                    )
                    "in $remaining"
                }
            } else {
                "Invalid Date"
            }
        } catch (e: ParseException) {
            Log.d("Polls", "Parse Exception: ${e.message}")
            "Invalid Date Format"
        }
    }

    private fun fetchPosts() {
        val databaseReference = FirebaseDatabase.getInstance()
            .getReference("posts")
            .child(societyId)
        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val posts = mutableListOf<Post>()
                for (postSnapshot in snapshot.children) {
                    val postId = postSnapshot.key ?: continue
                    val post = postSnapshot.getValue(Post::class.java)
                    if (post != null) {
                        posts.add(post.copy(postId = postId))
                    }
                }
                postsList = posts
//                postsAdapter.data = posts
                filterResults(binding.editTextSearchQuery.text.toString())
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(requireContext(), "Error: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupPostsRecyclerView(posts: List<Post>) {
        postsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = com.livein.tenant.home.R.layout.item_rv_post, // ensure this layout file matches your post item XML
            onBind = { view, post, _ ->
                // Get references to views in the item layout
                val textName = view.findViewById<TextView>(com.livein.tenant.home.R.id.text_name)
                val textDateAndTime = view.findViewById<TextView>(com.livein.tenant.home.R.id.text_date_and_time)
                val textPostDescription = view.findViewById<TextView>(com.livein.tenant.home.R.id.text_post_description)
                val imgPost = view.findViewById<ImageView>(com.livein.tenant.home.R.id.img_post)

                // Bind the data
                textName.text = post.name
                textDateAndTime.text = "${post.time}"
//                textDateAndTime.text = "${post.date} ${post.time}"
                textPostDescription.text = post.description

                // Load the image using Glide (make sure to add the Glide dependency)
                Glide.with(requireContext())
                    .load(post.imageUrl)
                    .into(imgPost)


            },
            onItemClick = { position ->


                SharedPrefManager.putString("postId", position.postId)
                navigator?.navigateTo(Destination.PostDetailsFragment)

            }
        )
        binding.rvSearchPostsList.layoutManager = LinearLayoutManager(requireContext())
        binding.rvSearchPostsList.adapter = postsAdapter
        postsAdapter.data = posts
    }

    companion object {
        private const val TAG = "SearchResultFragment"
        fun newInstance(): SearchResultFragment = SearchResultFragment()
    }
}
