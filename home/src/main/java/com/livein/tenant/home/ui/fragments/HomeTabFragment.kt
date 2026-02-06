package com.livein.tenant.home.ui.fragments

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.DateAndTimeUtils
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.Announcement
import com.livein.tenant.home.data.model.Bill
import com.livein.tenant.home.data.model.Comment
import com.livein.tenant.home.data.model.Post
import com.livein.tenant.home.databinding.FragmentHomeBinding
import com.livein.tenant.home.databinding.ItemRvAnnouncementBinding
import com.livein.tenant.home.ui.adapters.TabAdapter
import com.livein.tenant.home.ui.viewmodels.ExpensesViewModel
import com.livein.tenant.home.ui.viewmodels.HomeTabViewModel
import com.livein.tenant.home.ui.viewmodels.CollectionsViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.core.net.toUri
import com.livein.tenant.core.utils.NameUtils

//import com.google.firebase.appdistribution.gradle.NameUtils

class HomeTabFragment : Fragment() {

    private lateinit var binding: FragmentHomeBinding
    private var navigator: AppNavigator? = null

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String
    private lateinit var snapHelper: PagerSnapHelper

    // FAB variables
    private var isFabOpen = false
    private lateinit var mainFab: FloatingActionButton
    private lateinit var fab1: FloatingActionButton
    private lateinit var fab2: FloatingActionButton
    private lateinit var fab3: FloatingActionButton
    private lateinit var fab4: FloatingActionButton
    private lateinit var fab5: FloatingActionButton

    private var isAnnouncementsLoaded: Boolean = false
    private var isBillsLoaded: Boolean = false
    private var isFinancialsLoaded: Boolean = false
    private var isPostsLoaded: Boolean = false

    private var isApprovedShopOwner: Boolean = false
    private var isPendingShopOwner: Boolean = false

    private val viewModel: HomeTabViewModel by viewModels()
    private val expensesViewModel: ExpensesViewModel by viewModels()
    private val collectionsViewModel: CollectionsViewModel by viewModels()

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
    ): View {
        binding = FragmentHomeBinding.inflate(
            inflater,
            container,
            false
        )
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "Inside HomeTabFragment")


        // Retrieve user and society details
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")


        if (societyId.isNotEmpty() && userId.isNotEmpty()) {
            // Register for notifications using FCMTokenManager
            registerForNotifications(societyId, userId)

            // Request notification permission (Android 13+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // Set up FAB click listeners
        binding.floatingActionButton1.setOnClickListener {
            val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                data = "tel:100".toUri()
            }
            startActivity(dialIntent)
        }
        binding.floatingActionButton2.setOnClickListener {
            navigator?.navigateTo(Destination.NewPostFragment)
        }
        binding.floatingActionButton3.setOnClickListener {
            navigator?.navigateTo(Destination.VisitorsFragment)
        }
        binding.floatingActionButton4.setOnClickListener {
            // Navigate to the new Mess Menu fragment
            navigator?.navigateTo(Destination.MessMenuFragment)
        }
        // Remove click listener for shop owners - they can access shops through shops section
        binding.floatingActionButton5.setOnClickListener {
            // Do nothing - shop owners should not access "My Shops" from home FAB
            // They can access their shop through the shops section
        }


        setupTabs()
        setupFAB(view)
        loadUserRoleForShopAccess()

        // Fetch data via ViewModel
        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()) {
            viewModel.fetchAnnouncements(societyId)
            viewModel.fetchUnpaidBills(userId)
            viewModel.fetchPosts(societyId)
            expensesViewModel.fetchExpenses(societyId)
            collectionsViewModel.fetchCollections(societyId)
        } else {
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

        // show financial balance
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    expensesViewModel.expensesData,
                    collectionsViewModel.collectionsData
                ) { expensesResource, collectionsResource ->
                    Pair(expensesResource, collectionsResource)
                }.collect { (expensesRes, collectionsRes) ->
                    if (expensesRes is Resource.Success && collectionsRes is Resource.Success) {
                        val expensesData = expensesRes.data
                        val collectionsData = collectionsRes.data

                        // Prepare for date parsing
                        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
                        val calendar = Calendar.getInstance()
                        val currentYear = calendar.get(Calendar.YEAR)
                        val lastYear = currentYear - 1

                        // Compute total collections for current and last year.
                        var totalCollectionsCurrent = 0.0
                        var totalCollectionsLast = 0.0
                        collectionsData.collectionItems.forEach { item ->
                            try {
                                val date = dateFormat.parse(item.date)
                                if (date != null) {
                                    calendar.time = date
                                }
                                val year = calendar.get(Calendar.YEAR)
                                val amount =
                                    item.amount.replace("₹", "").trim().toDoubleOrNull() ?: 0.0
                                if (year == currentYear) {
                                    totalCollectionsCurrent += amount
                                } else if (year == lastYear) {
                                    totalCollectionsLast += amount
                                }
                            } catch (e: Exception) { /* Handle parse errors if needed */
                            }
                        }

                        // Compute total expenses for current and last year.
                        var totalExpensesCurrent = 0.0
                        var totalExpensesLast = 0.0
                        expensesData.expenseItems.forEach { item ->
                            try {
                                val date = dateFormat.parse(item.date)
                                calendar.time = date
                                val year = calendar.get(Calendar.YEAR)
                                val amount =
                                    item.amount.replace("₹", "").trim().toDoubleOrNull() ?: 0.0
                                if (year == currentYear) {
                                    totalExpensesCurrent += amount
                                } else if (year == lastYear) {
                                    totalExpensesLast += amount
                                }
                            } catch (e: Exception) { /* Handle parse errors if needed */
                            }
                        }

                        // Calculate balances.
                        val balanceCurrent = totalCollectionsCurrent - totalExpensesCurrent
                        val balanceLast = totalCollectionsLast - totalExpensesLast

                        // Update your UI TextViews.
                        binding.textCurrentYrBalance.text =
                            "Current year balance : ₹ $balanceCurrent"
                        binding.textLastYrBalance.text = "Last year balance : ₹ $balanceLast"
                    }
                }
            }
        }

        // Announcements
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.announcements.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally update UI to show loading for announcements
                        }

                        is Resource.Success -> {


                            if (resource.data.isEmpty()) {
                                binding.dotIndicatorHomeTab.visibility = View.GONE
                            } else {
                                binding.dotIndicatorHomeTab.visibility = View.VISIBLE
                                setupAnnouncementsRecyclerView(resource.data)
                            }

                            isAnnouncementsLoaded = true
                            checkLoadState()
                        }

                        is Resource.Error -> {
                            Snackbar.make(
                                binding.root,
                                "Announcements loading failed",
                                Snackbar.LENGTH_SHORT
                            ).show()
                            isAnnouncementsLoaded = true
                            checkLoadState()
                        }
                    }
                }
            }
        }

        // Posts
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.posts.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading state for posts
                        }

                        is Resource.Success -> {
                            if (resource.data.isEmpty()) {
                                binding.textPosts.visibility = View.GONE
                            } else {
                                binding.textPosts.visibility = View.VISIBLE
                                setupPostsRecyclerView(resource.data)
                            }

                            isPostsLoaded = true
                            checkLoadState()
                        }

                        is Resource.Error -> {
                            Snackbar.make(
                                binding.root,
                                "Posts loading failed",
                                Snackbar.LENGTH_SHORT
                            ).show()
                            isPostsLoaded = true
                            checkLoadState()
                        }
                    }
                }
            }
        }

        // Bills
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.unpaidBills.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading state for bills
                        }

                        is Resource.Success -> {
                            if (resource.data.isEmpty()) {
                                binding.textDueBills.visibility = View.GONE
                                binding.viewHlineDueBills.visibility = View.GONE
                            } else {
                                binding.textDueBills.visibility = View.VISIBLE
                                binding.viewHlineDueBills.visibility = View.VISIBLE
                                setupBillsRecyclerView(resource.data)
                            }
                            isBillsLoaded = true
                            checkLoadState()
                        }

                        is Resource.Error -> {
                            Snackbar.make(
                                binding.root,
                                "Bills loading failed",
                                Snackbar.LENGTH_SHORT
                            ).show()
                            isBillsLoaded = true
                            checkLoadState()
                        }
                    }
                }
            }
        }
    }

    // FAB
    private fun setupFAB(view: View) {
        mainFab = view.findViewById(R.id.floatingActionButton)
        fab1 = view.findViewById(R.id.floatingActionButton1)
        fab2 = view.findViewById(R.id.floatingActionButton2)
        fab3 = view.findViewById(R.id.floatingActionButton3)
        fab4 = view.findViewById(R.id.floatingActionButton4)
        fab5 = view.findViewById(R.id.floatingActionButton5)

        fab1.visibility = View.INVISIBLE
        fab2.visibility = View.INVISIBLE
        fab3.visibility = View.INVISIBLE
        fab4.visibility = View.INVISIBLE
        fab5.visibility = View.INVISIBLE

        mainFab.setOnClickListener {
            if (isFabOpen) closeFabMenu() else openFabMenu()
        }
    }

    private fun openFabMenu() {
        isFabOpen = true
        binding.floatingActionButton.setImageDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.ic_close)
        )
        fab1.visibility = View.VISIBLE
        fab2.visibility = View.VISIBLE
        fab3.visibility = View.VISIBLE
        fab4.visibility = View.VISIBLE
        // Hide fab5 (My Shops) for shop owners - they can access shops through shops section
        fab5.visibility = View.INVISIBLE
        if (isPendingShopOwner) {
            Toast.makeText(requireContext(), "Your Shop Owner account is pending approval.", Toast.LENGTH_LONG).show()
        }

        binding.cardApproveVisitor.visibility = View.VISIBLE
        binding.cardNewPost.visibility = View.VISIBLE
        binding.cardCallSecurity.visibility = View.VISIBLE
        binding.cardMessSubscription.visibility = View.VISIBLE

        fab1.animate().translationY(-resources.getDimension(R.dimen.fab1_translation))
            .setDuration(200).start()
        fab2.animate().translationY(-resources.getDimension(R.dimen.fab2_translation))
            .setDuration(200).start()
        fab3.animate().translationY(-resources.getDimension(R.dimen.fab3_translation))
            .setDuration(200).start()
        fab4.animate().translationY(-resources.getDimension(R.dimen.fab4_translation))
            .setDuration(200).start()
        // fab5 animation removed - button is hidden for all users
        binding.cardApproveVisitor.animate()
            .translationY(-resources.getDimension(R.dimen.fab3_translation)).setDuration(200)
            .start()
        binding.cardMessSubscription.animate()
            .translationY(-resources.getDimension(R.dimen.fab4_translation)).setDuration(200)
            .start()
        binding.cardNewPost.animate()
            .translationY(-resources.getDimension(R.dimen.fab2_translation)).setDuration(200)
            .start()
        binding.cardCallSecurity.animate()
            .translationY(-resources.getDimension(R.dimen.fab1_translation)).setDuration(200)
            .start()
    }

    private fun loadUserRoleForShopAccess() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseDatabase.getInstance().reference.child("users").child(uid)
        ref.get().addOnSuccessListener { snapshot ->
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            isApprovedShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))
            isPendingShopOwner = (role == "shop_owner" && status.equals("pending", ignoreCase = true))
        }
    }

    private fun closeFabMenu() {
        isFabOpen = false
        binding.floatingActionButton.setImageDrawable(
            ContextCompat.getDrawable(requireContext(), R.drawable.ic_add)
        )

        fab1.animate().translationY(0f).setDuration(200)
            .withEndAction { fab1.visibility = View.INVISIBLE }.start()
        fab2.animate().translationY(0f).setDuration(200)
            .withEndAction { fab2.visibility = View.INVISIBLE }.start()
        fab3.animate().translationY(0f).setDuration(200)
            .withEndAction { fab3.visibility = View.INVISIBLE }.start()
        fab4.animate().translationY(0f).setDuration(200)
            .withEndAction { fab4.visibility = View.INVISIBLE }.start()
        // fab5 animation removed - button is hidden for all users
        binding.cardApproveVisitor.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardApproveVisitor.visibility = View.INVISIBLE }.start()
        binding.cardMessSubscription.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardMessSubscription.visibility = View.INVISIBLE }.start()
        binding.cardNewPost.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardNewPost.visibility = View.INVISIBLE }.start()
        binding.cardCallSecurity.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardCallSecurity.visibility = View.INVISIBLE }.start()
    }


    // RecyclerView Setup
    private fun setupAnnouncementsRecyclerView(announcements: List<Announcement>) {
        val safeContext = context ?: return
        val adapter = GenericAdapter<Announcement>(
            context = safeContext,
            layoutResId = R.layout.item_rv_announcement,
            onBind = { view, announcement, _ ->
                val itemBinding = ItemRvAnnouncementBinding.bind(view)
                itemBinding.textAnnouncementTitle.text = announcement.title
                itemBinding.textAnnouncementDescription.text = announcement.description
            },
            onItemClick = { /* Handle announcement clicks if needed */ }
        )
        adapter.data = announcements

        binding.rvAnnouncements.apply {
            layoutManager = LinearLayoutManager(safeContext, LinearLayoutManager.HORIZONTAL, false)
            this.adapter = adapter
        }

        if (binding.rvAnnouncements.onFlingListener == null) {
            snapHelper = PagerSnapHelper()
            snapHelper.attachToRecyclerView(binding.rvAnnouncements)
        }


        // Setup dot indicator using the count from announcements
        binding.dotIndicatorHomeTab.setupDots(announcements.size)

        // Update dots as the RecyclerView scrolls
        binding.rvAnnouncements.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                val visiblePosition = layoutManager.findFirstVisibleItemPosition()
                binding.dotIndicatorHomeTab.updateSelectedDot(visiblePosition)
            }
        })
    }


    @SuppressLint("SetTextI18n")
    private fun setupBillsRecyclerView(unpaidBills: List<Bill>) {
        val safeContext = context ?: return
        val recyclerView = view?.findViewById<RecyclerView>(R.id.rv_bills_due)
        recyclerView?.layoutManager = LinearLayoutManager(safeContext)

        val adapter = GenericAdapter<Bill>(
            context = safeContext,
            layoutResId = R.layout.item_rv_bill,
            onBind = { view, bill, _ ->
                val textAmount = view.findViewById<TextView>(R.id.text_bill_amount)
                val textDate = view.findViewById<TextView>(R.id.text_bill_date)
                val textType = view.findViewById<TextView>(R.id.text_bill_type)
                val icon = view.findViewById<ImageView>(R.id.img_bill_icon)

                textAmount.text = "₹${bill.amount}"
                textType.text = "${bill.type.replaceFirstChar(Char::titlecase)} Bill"
                textDate.text = bill.month.replace("-", " ").replaceFirstChar(Char::titlecase)
                icon.setImageResource(getIconForType(bill.type))
            },
            onItemClick = { /* Handle bill click if needed */ }
        )
        adapter.data = unpaidBills
        recyclerView?.adapter = adapter
    }

    private fun setupPostsRecyclerView(posts: List<Post>) {
        val safeContext = context ?: return
        val recyclerView = view?.findViewById<RecyclerView>(R.id.rv_posts)
        recyclerView?.layoutManager = LinearLayoutManager(safeContext)

        val adapter = GenericAdapter<Post>(
            context = safeContext,
            layoutResId = R.layout.item_rv_post,
            onBind = { view, post, _ ->
                val textName = view.findViewById<TextView>(R.id.text_name)
                val textNameInitials = view.findViewById<TextView>(R.id.text_initial_letters)
                val textDateAndTime = view.findViewById<TextView>(R.id.text_date_and_time)
                val textPostDescription = view.findViewById<TextView>(R.id.text_post_description)
                val imgPost = view.findViewById<ImageView>(R.id.img_post)
                val imgSend = view.findViewById<ImageView>(R.id.img_send)
                val editTextComment = view.findViewById<EditText>(R.id.editText_comment)
                val textPostUserFlatDetails = view.findViewById<TextView>(R.id.text_flatDetails)

                textName.text = post.name
                textNameInitials.text = NameUtils.getInitials(post.name)
                textDateAndTime.text = DateAndTimeUtils.getRelativeTime(post.date, post.time)
                textPostDescription.text = post.description
                textPostUserFlatDetails.text = post.flatDetails
                Glide.with(requireContext()).load(post.imageUrl).into(imgPost)

                imgSend.setOnClickListener {
                    val commentText = editTextComment.text.toString().trim()
                    if (commentText.isEmpty()) {
                        Snackbar.make(binding.root, "Please enter a comment", Snackbar.LENGTH_SHORT)
                            .show()
                        return@setOnClickListener
                    }
                    val currentDate =
                        SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
                    val currentTime =
                        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    val comment = Comment(
                        commentId = "",
                        commentText = commentText,
                        date = currentDate,
                        time = currentTime,
                        flatDetails = flatDetails,
                        name = userName
                    )
                    viewModel.addComment(societyId, post.postId, comment) { success ->
                        if (success) {
                            Toast.makeText(requireContext(), "Comment added", Toast.LENGTH_SHORT)
                                .show()
                            editTextComment.setText("")
                        } else {
                            Toast.makeText(
                                requireContext(),
                                "Failed to add comment",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            onItemClick = { post ->
                SharedPrefManager.putString("postId", post.postId)

                navigator?.navigateTo(Destination.PostDetailsFragment)
            }
        )
        adapter.data = posts
        recyclerView?.adapter = adapter
    }

    private fun getIconForType(type: String): Int {
        return when (type) {
            "rent" -> R.drawable.ic_bills
            "gas" -> R.drawable.ic_gas_bill
            "water" -> R.drawable.ic_water_bill
            "electricity" -> R.drawable.ic_electricity_bill
            "maintenance" -> R.drawable.ic_bills
            "waste_management" -> R.drawable.hugeicons_waste
            else -> R.drawable.ic_bills
        }
    }


    private fun setupTabs() {
        val tabLayout = binding.tabLayout
        val viewPager = binding.viewPager
        val adapter = TabAdapter(requireActivity())
        viewPager.adapter = adapter
        TabLayoutMediator(tabLayout, viewPager) { tab, position ->
            tab.text = when (position) {
                0 -> "Society Collections"
                1 -> "Society Expenses"
                else -> null
            }
        }.attach()
        isFinancialsLoaded = true
        checkLoadState()
    }


    private fun checkLoadState() {

        if (isBillsLoaded && isFinancialsLoaded && isAnnouncementsLoaded && isPostsLoaded) {
            binding.progressBarHomeTab.visibility = View.GONE
            binding.textView2.visibility = View.VISIBLE
            binding.tabLayout.visibility = View.VISIBLE
            binding.viewPager.visibility = View.VISIBLE
            binding.textCurrentYrBalance.visibility = View.VISIBLE
            binding.textLastYrBalance.visibility = View.VISIBLE

            binding.nestedScrollView.viewTreeObserver.addOnGlobalLayoutListener(object :
                ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    // Restore scrollY saved in the ViewModel (or savedInstanceState)
                    binding.nestedScrollView.scrollTo(0, viewModel.scrollY)
                    // Remove the listener to prevent multiple callbacks.
                    binding.nestedScrollView.viewTreeObserver.removeOnGlobalLayoutListener(this)
                }
            })
        }


    }

    private fun registerForNotifications(societyId: String, userId: String) {
        if (societyId.isNotEmpty() && userId.isNotEmpty()) {
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    // Subscribe to society-specific topic
                    FCMTokenManager.subscribeToSocietyTopic(societyId)
                    
                    // Generate and save FCM token
                    val token = FCMTokenManager.generateAndSaveToken(societyId, userId)
                    if (token != null) {
                        Log.d(TAG, "✅ FCM token registered successfully")
                    } else {
                        Log.e(TAG, "❌ Failed to register FCM token")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error registering for notifications", e)
                }
            }
        }
    }


    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Log.d("HomeFragment", "Notification permission granted")
        } else {
            Log.d("HomeFragment", "Notification permission denied")
        }
    }

    override fun onPause() {
        super.onPause()
        // Save the current scroll position in the ViewModel's SavedStateHandle.
        viewModel.scrollY = binding.nestedScrollView.scrollY
        Log.d("HomeTabFragment", "Saved scrollY: ${binding.nestedScrollView.scrollY}")
    }

    companion object {
        private const val TAG = "HomeFragment"
    }
}

