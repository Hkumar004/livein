package com.livein.tenant.home.ui.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.PaymentResult
import com.livein.tenant.home.databinding.FragmentSubscriptionBinding
import com.livein.tenant.home.data.model.SubscriptionPlan
import com.livein.tenant.home.data.model.SubscriptionType
import com.livein.tenant.home.data.model.UserSubscription
import com.livein.tenant.home.payment.RazorpayManager
import com.livein.tenant.home.ui.viewmodels.PaymentUiState
import com.livein.tenant.home.ui.viewmodels.SubscriptionUiState
import com.livein.tenant.home.ui.viewmodels.SubscriptionViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.*

class SubscriptionFragment : Fragment() {

    private var _binding: FragmentSubscriptionBinding? = null
    private val binding get() = _binding!!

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

        setupRazorpay()
        setupClickListeners()
        observeViewModel()

        auth.currentUser?.uid?.let {
            viewModel.loadSubscription(it)
        }
    }

    private fun setupRazorpay() {
        razorpayManager = RazorpayManager(requireActivity()) { result ->
            val user = auth.currentUser ?: return@RazorpayManager
            val plan = selectedPlan ?: return@RazorpayManager

            if (result is PaymentResult.Success) {
                viewModel.verifyPayment(result, user.uid, plan)
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnIncreaseChild.setOnClickListener {
            viewModel.incrementChildCount()
        }

        binding.btnDecreaseChild.setOnClickListener {
            viewModel.decrementChildCount()
        }

        binding.btnSubscribeOneDay.setOnClickListener {
            startPayment(SubscriptionPlan(SubscriptionType.ONE_DAY))
        }

        binding.btnSubscribeOneWeek.setOnClickListener {
            startPayment(SubscriptionPlan(SubscriptionType.ONE_WEEK))
        }

        binding.btnSubscribeOneMonth.setOnClickListener {
            startPayment(SubscriptionPlan(SubscriptionType.ONE_MONTH))
        }

        binding.btnSubscribeTest.setOnClickListener {
            startPayment(SubscriptionPlan(SubscriptionType.TEST))
        }
    }

    private fun startPayment(plan: SubscriptionPlan) {
        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(context, "Please login to subscribe", Toast.LENGTH_SHORT).show()
            return
        }

        selectedPlan = plan

        viewModel.createOrder(user.uid, plan) { orderId ->
            val email = user.email ?: "user@livein.com"
            val phone = SharedPrefManager
                .getString(SharedPrefManager.KEY_CONTACT_NO)
                .ifEmpty { user.phoneNumber ?: "9999999999" }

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
                    is SubscriptionUiState.Loading -> Unit

                    is SubscriptionUiState.Success -> {
                        updateSubscriptionUI(state.subscription)
                    }

                    is SubscriptionUiState.Error -> {
                        Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.childCount.collect { count ->
                binding.tvChildCount.text = count.toString()
                updatePlanPrices(count)
            }
        }

        viewLifecycleOwner.lifecycleScope.launchWhenStarted {
            viewModel.paymentState.collect { state ->
                when (state) {
                    is PaymentUiState.Idle -> Unit

                    is PaymentUiState.Processing -> {
                        Toast.makeText(context, "Processing payment…", Toast.LENGTH_SHORT).show()
                    }

                    is PaymentUiState.Success -> {
                        Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                    }

                    is PaymentUiState.Error -> {
                        Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun updateSubscriptionUI(subscription: UserSubscription?) {
        if (subscription != null && subscription.isCurrentlyActive()) {

            binding.cardCurrentSubscription.visibility = View.VISIBLE

            val planName = when (subscription.plan) {
                "daily" -> "1 Day"
                "weekly" -> "1 Week"
                "monthly" -> "1 Month"
                "custom" -> "Custom"
                "test" -> "Test Plan (₹1)"
                else -> subscription.plan
            }

            binding.tvCurrentPlan.text = "Plan: $planName"

            try {
                val endInstant = Instant.parse(subscription.endDate)
                val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                binding.tvExpiryDate.text =
                    "Expires on: ${dateFormat.format(Date.from(endInstant))}"
            } catch (e: Exception) {
                binding.tvExpiryDate.text = "Expires on: ${subscription.endDate}"
            }

        } else {
            binding.cardCurrentSubscription.visibility = View.GONE
        }
    }

    private fun updatePlanPrices(count: Int) {
        // 1 Day
        val oneDayPrice = SubscriptionPlan.PRICE_PER_DAY * count
        binding.cardOneDay.findViewById<android.widget.TextView>(R.id.tv_price_one_day)?.text =
            "₹${oneDayPrice / 100}"

        // 1 Week
        val oneWeekPrice = SubscriptionType.ONE_WEEK.priceInPaise * count
        binding.cardOneWeek.findViewById<android.widget.TextView>(R.id.tv_price_one_week)?.text =
            "₹${oneWeekPrice / 100}"

        // 1 Month
        val oneMonthPrice = SubscriptionType.ONE_MONTH.priceInPaise * count
        binding.cardOneMonth.findViewById<android.widget.TextView>(R.id.tv_price_one_month)?.text =
            "₹${oneMonthPrice / 100}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::razorpayManager.isInitialized) {
            razorpayManager.cleanup()
        }
        _binding = null
    }
}
