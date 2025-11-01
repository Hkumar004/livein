package com.livein.tenant.services.ui.fragments

import android.app.Dialog
import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.utils.NetworkUtils.isNetworkAvailable
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.services.R
import com.livein.tenant.services.data.model.ServiceRequest
import com.livein.tenant.services.databinding.FragmentServicesTabBinding
import com.livein.tenant.services.ui.activities.PayBillsActivity
import com.livein.tenant.services.ui.viewmodels.ServicesTabViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ServicesTabFragment : Fragment() {

    private lateinit var binding: FragmentServicesTabBinding
    private val viewModel: ServicesTabViewModel by viewModels()
    private var navigator: AppNavigator? = null

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    // FAB menu state.
    private var isFabOpen = false
    private lateinit var mainFab: FloatingActionButton
    private lateinit var fab1: FloatingActionButton
    private lateinit var fab2: FloatingActionButton

    override fun onAttach(context: android.content.Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentServicesTabBinding.inflate(inflater, container, false)
        userId = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val safeContext = context ?: return
        if (safeContext.isNetworkAvailable()) {
//            Toast.makeText(safeContext, flatDetails, Toast.LENGTH_SHORT).show()
            viewModel.fetchServiceRequests(societyId,flatDetails)
        } else {
            Snackbar.make(
                binding.root,
                "No Connection",
                Snackbar.LENGTH_SHORT
            ).show()
        }

        setupCardListeners()

        mainFab = view.findViewById(R.id.floatingActionButton)
        fab1 = view.findViewById(R.id.floatingActionButton1)
        fab2 = view.findViewById(R.id.floatingActionButton2)
        fab1.visibility = View.INVISIBLE
        fab2.visibility = View.INVISIBLE

        mainFab.setOnClickListener {
            if (isFabOpen) closeFabMenu() else openFabMenu()
        }

        // Observe service requests from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.serviceRequests.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> { /* Optionally show loading */
                        }

                        is Resource.Success -> {
                            setupRequestsRecyclerView(resource.data)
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

    private fun setupCardListeners() {
        // Billing card listeners.
        binding.cardRentBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "rent")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )
        }
        binding.cardWaterBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "water")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )
        }
        binding.cardElectricityBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "electricity")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )
        }
        binding.cardGasBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "gas")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )
        }
        binding.cardWasteBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "waste")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )
        }
        binding.cardMaintainanceBill.setOnClickListener {
            SharedPrefManager.putString("PayBillType", "maintenance")
            startActivity(
                Intent(
                    requireActivity(),
                    PayBillsActivity::class.java
                )
            )

        }

        // Service card listeners.
        binding.cardServicePlumbing.setOnClickListener { showServiceDialog("Plumbing") }
        binding.cardServiceElectrical.setOnClickListener { showServiceDialog("Electrical") }
        binding.cardServiceCleaning.setOnClickListener { showServiceDialog("Cleaning") }
        binding.cardServiceOther.setOnClickListener { showServiceDialog("Other") }

        // Community Services card listeners.
        binding.cardExploreShops.setOnClickListener {
            navigator?.navigateTo(com.livein.tenant.core.navigation.Destination.ExploreShops)
        }

        binding.floatingActionButton1.setOnClickListener {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:slotinsolutions@gmail.com?subject=${Uri.encode("Livein Tenant Complaint: UserID - $userId")}")
            }
            if (intent.resolveActivity(requireActivity().packageManager) != null) {
                startActivity(intent)
            } else {
                Toast.makeText(requireContext(), "No email app found", Toast.LENGTH_SHORT).show()
            }
        }
        binding.floatingActionButton2.setOnClickListener { showServiceDialog("Other") }
    }

    private fun openFabMenu() {
        isFabOpen = true
        binding.floatingActionButton.setImageDrawable(
            ContextCompat.getDrawable(
                requireContext(),
                R.drawable.ic_close
            )
        )
        fab1.visibility = View.VISIBLE
        fab2.visibility = View.VISIBLE
        binding.cardNewService.visibility = View.VISIBLE
        binding.cardRaiseCompalaint.visibility = View.VISIBLE

        fab1.animate().translationY(-resources.getDimension(R.dimen.fab1_translation))
            .setDuration(200).start()
        fab2.animate().translationY(-resources.getDimension(R.dimen.fab2_translation))
            .setDuration(200).start()
        binding.cardNewService.animate()
            .translationY(-resources.getDimension(R.dimen.fab2_translation)).setDuration(200)
            .start()
        binding.cardRaiseCompalaint.animate()
            .translationY(-resources.getDimension(R.dimen.fab1_translation)).setDuration(200)
            .start()
    }

    private fun closeFabMenu() {

        isFabOpen = false
        binding.floatingActionButton.setImageDrawable(
            ContextCompat.getDrawable(
                requireContext(),
                R.drawable.ic_add
            )
        )
        fab1.animate().translationY(0f).setDuration(200)
            .withEndAction { fab1.visibility = View.INVISIBLE }.start()
        fab2.animate().translationY(0f).setDuration(200)
            .withEndAction { fab2.visibility = View.INVISIBLE }.start()
        binding.cardRaiseCompalaint.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardRaiseCompalaint.visibility = View.INVISIBLE }.start()
        binding.cardNewService.animate().translationY(0f).setDuration(200)
            .withEndAction { binding.cardNewService.visibility = View.INVISIBLE }.start()
    }

    private fun showServiceDialog(serviceType: String) {
        val safeContext = context ?: return
        val dialog = Dialog(requireContext())
        dialog.setContentView(R.layout.dialog_service_request)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val margin = 50
        dialog.window?.setLayout(
            Resources.getSystem().displayMetrics.widthPixels - (2 * margin),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val contactEditText = dialog.findViewById<EditText>(R.id.textContactNo)
        val infoEditText = dialog.findViewById<EditText>(R.id.textadditionalInfo)
        val btnConfirm = dialog.findViewById<Button>(R.id.btn_confirm)
        val btnCancel = dialog.findViewById<Button>(R.id.btn_cancel)

        btnConfirm.setOnClickListener {
            val contact = contactEditText.text.toString()
            val info = infoEditText.text.toString()
            val currentDate = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date())
            if (contact.isNotEmpty() && info.isNotEmpty()) {

                if (safeContext.isNetworkAvailable()) {
                    viewModel.saveServiceRequest(
                        societyId, mapOf(
                            "contactNo" to contact,
                            "details" to info,
                            "flatDetails" to flatDetails,
                            "requestType" to serviceType,
                            "requestedOn" to currentDate,
                            "status" to "Not Resolved"
                        )
                    ) { result ->
                        when (result) {
                            is Resource.Success -> Toast.makeText(
                                requireContext(),
                                "Request submitted successfully!",
                                Toast.LENGTH_SHORT
                            ).show()

                            is Resource.Error -> Toast.makeText(
                                requireContext(),
                                "Failed to submit request.",
                                Toast.LENGTH_SHORT
                            ).show()

                            else -> {}
                        }
                    }
                } else {
                    Snackbar.make(
                        binding.root,
                        "No Connection",
                        Snackbar.LENGTH_SHORT
                    ).show()
                }

            } else {
                Toast.makeText(requireContext(), "Please fill all details", Toast.LENGTH_SHORT)
                    .show()
            }
            dialog.dismiss()
        }

        btnCancel.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun setupRequestsRecyclerView(requestsList: List<ServiceRequest>) {
        binding.rvPastRequests.layoutManager = LinearLayoutManager(context ?: return)
        val adapter = GenericAdapter<ServiceRequest>(
            context = requireContext(),
            layoutResId = R.layout.item_rv_service_history,
            onBind = { view, request, _ ->
                val serviceIdTextView = view.findViewById<TextView>(R.id.text_service_id)
                val dateTimeTextView = view.findViewById<TextView>(R.id.text_service_date_time)
                val statusTextView = view.findViewById<TextView>(R.id.text_service_status)
                serviceIdTextView.text = "#${request.requestId}"
                dateTimeTextView.text = request.requestedOn
                statusTextView.text = request.status
            },
            onItemClick = { request -> }
        )
        binding.rvPastRequests.adapter = adapter
        adapter.data = requestsList
    }

    companion object {
        private const val TAG = "ServicesTabFragment"
        fun newInstance(): ServicesTabFragment = ServicesTabFragment()
    }
}
