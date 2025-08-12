package com.livein.tenant.bookings.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.bookings.R
import com.livein.tenant.bookings.databinding.FragmentBookedFacilitiesBinding
import com.livein.tenant.bookings.data.model.Facility
import com.livein.tenant.core.utils.SharedPrefManager
import org.imaginativeworld.whynotimagecarousel.ImageCarousel
import org.imaginativeworld.whynotimagecarousel.model.CarouselItem


class BookedFacilitiesFragment : Fragment() {

    private lateinit var binding: FragmentBookedFacilitiesBinding
    private lateinit var lastBookedDate: String

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentBookedFacilitiesBinding.inflate(inflater, container, false)

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")

        fetchFacilities()

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<ImageView>(R.id.img_back_booked_facilities).setOnClickListener {

            requireActivity().onBackPressedDispatcher.onBackPressed()

        }
    }

    private fun setupBookingsRecyclerView(facilities: List<Facility>) {
        val recyclerView = view?.findViewById<RecyclerView>(R.id.rv_booked_facilities)
        recyclerView?.layoutManager = LinearLayoutManager(requireContext())

        val adapter: GenericAdapter<Facility> = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_facility_booked,
            onBind = { view, facility, _ ->
                val facilityName = view.findViewById<TextView>(R.id.text_facility_name)
                val facilityLocation = view.findViewById<TextView>(R.id.text_facility_location)
                val facilityRate = view.findViewById<TextView>(R.id.textView3)
                val carousel = view.findViewById<ImageCarousel>(R.id.carousel_facility)

                // Bind facility data
                facilityName.text = facility.name
                facilityLocation.text = facility.location
                facilityRate.text = facility.lastBookingDate  // Use facility-specific date

                // Setup carousel
                carousel.registerLifecycle(viewLifecycleOwner.lifecycle)
                val carouselItems = facility.images.map { imageUrl ->
                    CarouselItem(imageUrl = imageUrl)
                }
                carousel.setData(carouselItems)
            }
        )


        // Assign facilities list to adapter's data
        adapter.data = facilities

        // Set adapter to RecyclerView
        recyclerView?.adapter = adapter
    }




    private fun fetchFacilities() {
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val databaseReference = FirebaseDatabase.getInstance().getReference("facilities").child(societyId)

        databaseReference.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(dataSnapshot: DataSnapshot) {
                val facilitiesList = mutableListOf<Facility>()

                for (facilitySnapshot in dataSnapshot.children) {
                    val facilityId = facilitySnapshot.key ?: continue
                    val facility = facilitySnapshot.getValue(Facility::class.java)

                    if (facility != null) {
                        // Check if the current user has bookings in this facility
                        val bookingsSnapshot = facilitySnapshot.child("bookings").child(currentUserId)
                        if (bookingsSnapshot.exists()) {
                            // Find the latest booking date for this user
                            var latestDate: String? = null
                            for (bookingSnapshot in bookingsSnapshot.children) {
                                val dateStr = bookingSnapshot.child("date").value as? String
                                if (dateStr != null) {
                                    if (latestDate == null || dateStr > latestDate) {
                                        latestDate = dateStr
                                    }
                                }
                            }
                            // Create an updated facility with its own booking date
                            val updatedFacility = facility.copy(
                                facilityId = facilityId,
                                lastBookingDate = latestDate ?: ""
                            )
                            facilitiesList.add(updatedFacility)
                        }
                    }
                }

                if (facilitiesList.isEmpty()){
                    binding.imageView7.visibility = View.VISIBLE
                    binding.textView11.visibility = View.VISIBLE
                }
                // Pass the filtered and updated facilities list to the RecyclerView setup
                setupBookingsRecyclerView(facilitiesList)
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(requireContext(), "Error: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }




    companion object {
        private const val TAG = "BookingsFragment"
        fun newInstance(): BookedFacilitiesFragment = BookedFacilitiesFragment()
    }
}
