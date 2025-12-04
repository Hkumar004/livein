package com.livein.tenant.food

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.databinding.FragmentRequestFoodBinding
import com.livein.tenant.firebase.chef.ChefRequest
import com.livein.tenant.firebase.chef.ChefRequestRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RequestFoodFragment : Fragment() {

    private var _binding: FragmentRequestFoodBinding? = null
    private val binding get() = _binding!!

    private val repo = ChefRequestRepository()
    private val uiScope = CoroutineScope(Job() + Dispatchers.Main)
    private var statusListener: ValueEventListener? = null
    private var historyListener: ValueEventListener? = null
    private lateinit var historyAdapter: RequestHistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRequestFoodBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Setup RecyclerView for history
        historyAdapter = RequestHistoryAdapter()
        binding.rvRequestHistory.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRequestHistory.adapter = historyAdapter

        binding.btnBroadcastRequest.setOnClickListener {
            broadcastRequest()
        }

        startStatusListener()
        startHistoryListener()
    }

    private fun broadcastRequest() {
        val desc = binding.etFoodDescription.text.toString().trim()
        val quantity = binding.etQuantity.text.toString().toIntOrNull() ?: 1

        if (desc.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter what you want to eat", Toast.LENGTH_SHORT).show()
            return
        }

        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(requireContext(), "Please login first", Toast.LENGTH_SHORT).show()
            return
        }

        val tenantName = SharedPrefManager.getString("userName")
        val tenantPhone = SharedPrefManager.getString("contactNo")
        val societyId = SharedPrefManager.getString("societyId")

        if (tenantName.isEmpty() || tenantPhone.isEmpty() || societyId.isEmpty()) {
            Toast.makeText(requireContext(), "Profile data missing, please re-login", Toast.LENGTH_LONG).show()
            return
        }

        val request = ChefRequest(
            tenantId = user.uid,
            tenantName = tenantName,
            tenantPhone = tenantPhone,
            societyId = societyId,
            foodDescription = desc,
            quantity = quantity,
            status = "PENDING"
        )

        uiScope.launch {
            try {
                repo.createRequest(request)
                Toast.makeText(requireContext(), "Request broadcasted", Toast.LENGTH_SHORT).show()
                binding.etFoodDescription.setText("")
                binding.etQuantity.setText("")
            } catch (e: Exception) {
                Toast.makeText(requireContext(), "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun startStatusListener() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        statusListener = repo.listenTenantActiveRequest(
            tenantId = user.uid,
            onChange = { req ->
                if (req == null) {
                    binding.tvRequestStatus.text = "No active request"
                    binding.layoutAcceptedInfo.visibility = View.GONE
                } else {
                    binding.tvRequestStatus.text = "Status: ${req.status}"
                    if (req.status == "ACCEPTED" && req.acceptedByChefName != null) {
                        binding.layoutAcceptedInfo.visibility = View.VISIBLE
                        binding.tvChefName.text = req.acceptedByChefName
                        val chefPhone = req.acceptedByChefPhone ?: "N/A"
                        binding.tvChefPhone.text = "Phone: $chefPhone"
                    } else {
                        binding.layoutAcceptedInfo.visibility = View.GONE
                    }
                }
            },
            onError = {
                Toast.makeText(requireContext(), "Status error: ${it.message}", Toast.LENGTH_LONG).show()
            }
        )
    }

    private fun startHistoryListener() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        historyListener = repo.listenTenantAllRequests(
            tenantId = user.uid,
            onList = { requests ->
                historyAdapter.updateRequests(requests)
                binding.tvHistoryCount.text = "Total Requests: ${requests.size}"
            },
            onError = {
                Toast.makeText(requireContext(), "History error: ${it.message}", Toast.LENGTH_LONG).show()
            }
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        statusListener?.let { listener ->
            com.google.firebase.database.FirebaseDatabase.getInstance()
                .getReference("ChefRequests")
                .removeEventListener(listener)
        }
        historyListener?.let { listener ->
            com.google.firebase.database.FirebaseDatabase.getInstance()
                .getReference("ChefRequests")
                .removeEventListener(listener)
        }
        _binding = null
    }
}


