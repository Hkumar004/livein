package com.livein.tenant.home.ui.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.data.model.PaymentResult
import com.livein.tenant.home.data.model.SubscriptionPlan
import com.livein.tenant.home.data.model.SubscriptionType
import com.livein.tenant.home.data.model.UserSubscription
import com.livein.tenant.home.databinding.FragmentSubscriptionBinding
import com.livein.tenant.home.payment.RazorpayManager
import com.livein.tenant.home.ui.viewmodels.PaymentUiState
import com.livein.tenant.home.ui.viewmodels.SubscriptionUiState
import com.livein.tenant.home.ui.viewmodels.SubscriptionViewModel
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.*

class SubscriptionFragment : Fragment() {

    private var _binding: FragmentSubscriptionBinding? = null
    private val binding
        get() = _binding!!

    private val viewModel: SubscriptionViewModel by viewModels()
    private lateinit var razorpayManager: RazorpayManager
    private val auth = FirebaseAuth.getInstance()

    private var selectedPlan: SubscriptionPlan? = null

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSubscriptionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Log.d(TAG, "onViewCreated: Initializing subscription fragment")

        setupRazorpay()
        setupClickListeners()
        observeViewModel()

        auth.currentUser?.uid?.let {
            Log.d(TAG, "onViewCreated: Loading subscription for userId=$it")
            viewModel.loadSubscription(it)
        }
                ?: Log.w(TAG, "onViewCreated: No authenticated user found")
    }

    override fun onResume() {
        super.onResume()
        if (::razorpayManager.isInitialized) {
            razorpayManager.attachListener()
        }
    }

    private var tempChildInfo: com.livein.tenant.home.data.model.ChildInfo? = null
    private var tempParentInfo: com.livein.tenant.home.data.model.ParentInfo? = null

    private fun setupRazorpay() {
        Log.d(TAG, "setupRazorpay: Initializing RazorpayManager")
        razorpayManager =
                RazorpayManager(requireActivity()) { result ->
                    val user =
                            auth.currentUser
                                    ?: run {
                                        Log.e(TAG, "Razorpay callback: No authenticated user")
                                        return@RazorpayManager
                                    }
                    val plan =
                            selectedPlan
                                    ?: run {
                                        Log.e(TAG, "Razorpay callback: No plan selected")
                                        return@RazorpayManager
                                    }
                    val childInfo =
                            tempChildInfo
                                    ?: run {
                                        Log.e(TAG, "Razorpay callback: No child info")
                                        return@RazorpayManager
                                    }
                    val parentInfo =
                            tempParentInfo
                                    ?: run {
                                        Log.e(TAG, "Razorpay callback: No parent info")
                                        return@RazorpayManager
                                    }

                    if (result is PaymentResult.Success) {
                        Log.d(TAG, "Razorpay callback: Payment successful - ${result.paymentId}")
                        viewModel.verifyPayment(result, user.uid, plan, childInfo, parentInfo)
                    } else {
                        Log.e(TAG, "Razorpay callback: Payment failed - $result")
                    }
                }
    }

    private fun setupClickListeners() {

        binding.btnAddAnotherChild.setOnClickListener {
            Log.d(TAG, "btnAddAnotherChild: Scrolling to plans section")
            // Smooth scroll to the plans header
            binding.root.smoothScrollTo(0, binding.tvPlansHeader.top - 50)
        }

        binding.btnSubscribeOneDay.setOnClickListener {
            showChildDetailsDialog(SubscriptionPlan(SubscriptionType.ONE_DAY))
        }

        binding.btnSubscribeOneWeek.setOnClickListener {
            showChildDetailsDialog(SubscriptionPlan(SubscriptionType.ONE_WEEK))
        }

        binding.btnSubscribeOneMonth.setOnClickListener {
            showChildDetailsDialog(SubscriptionPlan(SubscriptionType.ONE_MONTH))
        }

        binding.btnSubscribeTest.setOnClickListener {
            showChildDetailsDialog(SubscriptionPlan(SubscriptionType.TEST))
        }
    }

    private fun showChildDetailsDialog(plan: SubscriptionPlan) {
        Log.d(TAG, "showChildDetailsDialog: Showing dialog for plan=${plan.type.name}")
        val bottomSheet =
                com.livein.tenant.home.ui.dialogs.ChildDetailsBottomSheet { childInfo, parentInfo ->
                    Log.d(
                            TAG,
                            "showChildDetailsDialog: Received child=${childInfo.name}, parent=${parentInfo.parentName}"
                    )
                    tempChildInfo = childInfo
                    tempParentInfo = parentInfo
                    startPayment(plan)
                }
        bottomSheet.show(
                parentFragmentManager,
                com.livein.tenant.home.ui.dialogs.ChildDetailsBottomSheet.TAG
        )
    }

    private fun startPayment(plan: SubscriptionPlan) {
        Log.d(TAG, "startPayment: Starting payment for plan=${plan.type.name}")
        val user = auth.currentUser
        if (user == null) {
            Log.e(TAG, "startPayment: User not authenticated")
            Toast.makeText(context, "Please login to subscribe", Toast.LENGTH_SHORT).show()
            return
        }

        selectedPlan = plan
        Log.d(TAG, "startPayment: Creating order for userId=${user.uid}")

        viewModel.createOrder(user.uid, plan) { orderId ->
            Log.d(TAG, "startPayment: Order created - orderId=$orderId")
            val email = user.email ?: "user@livein.com"
            val phone =
                    SharedPrefManager.getString(SharedPrefManager.KEY_CONTACT_NO).ifEmpty {
                        user.phoneNumber ?: "9999999999"
                    }

            Log.d(TAG, "startPayment: Initiating Razorpay with email=$email, phone=$phone")
            razorpayManager.initiatePayment(
                    plan = plan,
                    orderId = orderId,
                    email = email,
                    phone = phone,
            )
        }
    }

    private fun observeViewModel() {

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.subscriptionState.collect { state ->
                when (state) {
                    is SubscriptionUiState.Loading -> {
                        Log.d(TAG, "observeViewModel: Subscription state = Loading")
                    }
                    is SubscriptionUiState.Success -> {
                        Log.d(
                                TAG,
                                "observeViewModel: Subscription state = Success (${state.subscriptions.size} subscriptions)"
                        )
                        updateSubscriptionUI(state.subscriptions)
                    }
                    is SubscriptionUiState.Error -> {
                        Log.e(TAG, "observeViewModel: Subscription state = Error: ${state.message}")
                        Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.paymentState.collect { state ->
                when (state) {
                    is PaymentUiState.Idle -> {
                        Log.d(TAG, "observeViewModel: Payment state = Idle")
                    }
                    is PaymentUiState.Processing -> {
                        Log.d(TAG, "observeViewModel: Payment state = Processing")
                        Toast.makeText(context, "Processing payment…", Toast.LENGTH_SHORT).show()
                    }
                    is PaymentUiState.Success -> {
                        Log.d(TAG, "observeViewModel: Payment state = Success: ${state.message}")
                        Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                    }
                    is PaymentUiState.Error -> {
                        Log.e(TAG, "observeViewModel: Payment state = Error: ${state.message}")
                        Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun updateSubscriptionUI(subscriptions: List<UserSubscription>) {
        Log.d(TAG, "updateSubscriptionUI: Updating UI with ${subscriptions.size} subscriptions")
        if (subscriptions.isNotEmpty()) {
            binding.cardCurrentSubscription.visibility = View.VISIBLE
            binding.tvCurrentPlan.text = "Active Subscriptions: ${subscriptions.size}"

            // For now, just show the latest one or a summary
            val latest = subscriptions.maxByOrNull { it.endDate } ?: return

            val planName =
                    when (latest.plan) {
                        "daily" -> "1 Day"
                        "weekly" -> "1 Week"
                        "monthly" -> "1 Month"
                        "custom" -> "Custom"
                        "test" -> "Test Plan (₹1)"
                        else -> latest.plan
                    }

            binding.tvCurrentPlan.text = "Latest: $planName for ${latest.childInfo.name}"

            try {
                val endInstant = Instant.parse(latest.endDate)
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                binding.tvExpiryDate.text =
                        "Expires on: ${dateFormat.format(Date.from(endInstant))}"
            } catch (e: Exception) {
                binding.tvExpiryDate.text = "Expires on: ${latest.endDate}"
            }
        } else {
            binding.cardCurrentSubscription.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "onDestroyView: Cleaning up")
        if (::razorpayManager.isInitialized) {
            razorpayManager.cleanup()
        }
        _binding = null
    }

    companion object {
        private const val TAG = "SubscriptionFragment"
    }
}
