package com.livein.tenant.bookings.ui.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.bookings.R
import com.livein.tenant.bookings.databinding.FragmentBookingsBinding
import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.bookings.ui.viewmodels.BookingsViewModel
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.bookings.ui.activities.ConfirmBookingActivity
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch
import org.imaginativeworld.whynotimagecarousel.ImageCarousel
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class BookingsFragment : Fragment() {

    private lateinit var binding: FragmentBookingsBinding
    private val viewModel: BookingsViewModel by viewModels()
    private lateinit var societyId: String
    private lateinit var userId: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentBookingsBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""


        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()) {
            viewModel.fetchFacilities(societyId)
        } else {
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

        // Observe facilities from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.facilities.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> { /* Optionally show loading */
                        }

                        is Resource.Success -> {
                            setupBookingsRecyclerView(resource.data)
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
    }

    private fun setupBookingsRecyclerView(facilities: List<Facility>) {
        val safeContext = context ?: return
        val adapter = GenericAdapter<Facility>(
            context = safeContext,
            layoutResId = R.layout.item_facility_booking,
            onBind = { view, meeting, _ -> bindFacility(view, meeting) },
            onItemClick = {
            }
        )
        adapter.data = facilities
        binding.rvBooking.apply {
            layoutManager = LinearLayoutManager(safeContext, LinearLayoutManager.VERTICAL, false)
            this.adapter = adapter
        }
    }


    private fun bindFacility(view: View, facility: Facility) {
        val facilityName = view.findViewById<TextView>(R.id.text_facility_name)
        val facilityLocation = view.findViewById<TextView>(R.id.text_facility_location)
        val facilityRate = view.findViewById<TextView>(R.id.textView3)
        val carousel = view.findViewById<ImageCarousel>(R.id.carousel_facility)
        val bookButton = view.findViewById<Button>(R.id.button)

        facilityName.text = facility.name
        facilityLocation.text = facility.location
        facilityRate.text = "₹${facility.rate} / day"

        // Setup image carousel.
        carousel.registerLifecycle(viewLifecycleOwner.lifecycle)
        val carouselItems = facility.images.map { imageUrl ->
            CarouselItem(imageUrl = imageUrl)
        }
        carousel.setData(carouselItems)

        // When the book button is clicked, launch the date picker.
        bookButton.setOnClickListener {
            showDatePicker(facility)
        }

    }

    private fun showDatePicker(facility: Facility) {
        viewLifecycleOwner.lifecycleScope.launch {
            // Fetch unavailable dates for this facility.
            val unavailableDatesResource =
                viewModel.getUnavailableDates(societyId, facility.facilityId)
            if (unavailableDatesResource is Resource.Success) {
                val unavailableDates = unavailableDatesResource.data

                val today = LocalDate.now()
                val constraintsBuilder = CalendarConstraints.Builder()
                    .setValidator(DateValidatorExcluding(unavailableDates, today.toEpochDay()))
                val datePicker = MaterialDatePicker.Builder.datePicker()
                    .setTitleText("Select Booking Date")
                    .setCalendarConstraints(constraintsBuilder.build())
                    .build()
                datePicker.addOnPositiveButtonClickListener { selection ->
                    val selectedDate = Instant.ofEpochMilli(selection).atZone(ZoneId.systemDefault()).toLocalDate()
                    val dateString = selectedDate.toString() // This converts to "yyyy-MM-dd" format
                    val intent = Intent(requireActivity(), ConfirmBookingActivity::class.java).apply {
                        putExtra("facility_id", facility.facilityId)
                        putExtra("facility_name", facility.name)
                        putExtra("facility_location", facility.location)
                        putExtra("booking_date", dateString)  // Now passing a String
                        putExtra("amount", facility.rate)
                    }

                    startActivity(intent)
                }
                datePicker.show(parentFragmentManager, "date_picker")
            } else {
                Toast.makeText(
                    requireContext(),
                    "Failed to fetch unavailable dates",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}
