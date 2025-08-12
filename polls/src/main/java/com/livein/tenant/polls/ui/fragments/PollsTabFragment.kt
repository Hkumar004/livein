package com.livein.tenant.polls.ui.fragments


import android.animation.ValueAnimator
import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.transition.MaterialFadeThrough
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.polls.R
import com.livein.tenant.polls.data.model.Poll
import com.livein.tenant.polls.data.model.PollOption
import com.livein.tenant.polls.databinding.FragmentPollsBinding
import com.livein.tenant.polls.databinding.ItemRvPollBinding
import com.livein.tenant.polls.ui.viewmodels.PollsTabViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale


class PollsTabFragment : Fragment() {

    private lateinit var binding: FragmentPollsBinding
    private lateinit var pollsAdapter: GenericAdapter<Poll>
    private lateinit var recyclerView: RecyclerView
    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    private var isFabOpen = false

    // References to the FABs
    private lateinit var mainFab: FloatingActionButton
    private lateinit var fab1: FloatingActionButton

    private val viewModel: PollsTabViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {

        userId = FirebaseAuth.getInstance().currentUser?.uid!!
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")

        binding = FragmentPollsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupFAB(view)
        // Fetch data via ViewModel
        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()){
            viewModel.fetchPolls(societyId)
        }else{
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.polls.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally update UI to show loading for announcements
                        }

                        is Resource.Success -> {


                            if (resource.data.isEmpty()) {
//                                binding.dotIndicatorHomeTab.visibility = View.GONE
                            } else {
//                                binding.dotIndicatorHomeTab.visibility = View.VISIBLE
                                setupPollsRecyclerView(resource.data)
                            }
                        }

                        is Resource.Error -> {
                            Snackbar.make(
                                binding.root,
                                "Announcements loading failed",
                                Snackbar.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }


    private fun setupFAB(view: View) {
        // Initialize FAB references
        mainFab = view.findViewById(R.id.floatingActionButton)
        fab1 = view.findViewById(R.id.floatingActionButton1)

        fab1.visibility = View.INVISIBLE

        // Set click listener on the main FAB
        mainFab.setOnClickListener {
            if (isFabOpen) {
                closeFabMenu()
            } else {
                openFabMenu()
            }
        }

        fab1.setOnClickListener {
            val newPollBottomSheet = NewPollBottomSheet()
            newPollBottomSheet.show(parentFragmentManager, "NewPollBottomSheet")
        }
    }
    // Animate the FABs outwards
    private fun openFabMenu() {
        isFabOpen = true

        binding.floatingActionButton.setImageDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.ic_close))
        // Make the extra FABs visible so that they can animate
        fab1.visibility = View.VISIBLE

        binding.cardNewPoll.visibility = View.VISIBLE


        // Animate the FABs from the main FAB’s position out to their designated positions.
        // Adjust the translation values as needed.
        fab1.animate().translationY(-resources.getDimension(R.dimen.fab1_translation))
            .setDuration(200)
            .start()

        binding.cardNewPoll.animate().translationY(-resources.getDimension(R.dimen.fab1_translation))
            .setDuration(200)
            .start()

    }

    // Animate the FABs back in
    private fun closeFabMenu() {
        isFabOpen = false
        binding.floatingActionButton.setImageDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.ic_add))

        fab1.animate().translationY(0f)
            .setDuration(200)
            .withEndAction {
                fab1.visibility = View.INVISIBLE
            }
            .start()

        binding.cardNewPoll.animate().translationY(0f)
            .setDuration(200)
            .withEndAction {
                binding.cardNewPoll.visibility = View.INVISIBLE}
            .start()
    }


    private fun setupPollsRecyclerView(polls:List<Poll>) {
        val safeContext = context ?: return
        val recyclerView = view?.findViewById<RecyclerView>(R.id.rv_polls)
        recyclerView?.layoutManager = LinearLayoutManager(safeContext)

        val adapter = GenericAdapter<Poll>(
            context = safeContext,
            layoutResId = R.layout.item_rv_poll,
            onBind = { view, poll, _ ->
                bindPoll(view, poll, userId)
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        adapter.data = polls
        recyclerView?.adapter = adapter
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


    companion object {
        fun newInstance(): PollsTabFragment = PollsTabFragment()
    }
}