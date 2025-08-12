package com.livein.tenant.community.ui.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.community.databinding.FragmentEmergencyNumbersBinding
import com.livein.tenant.community.ui.viewmodels.EmergencyNumbersViewModel
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class EmergencyNumbersFragment : Fragment() {

    private lateinit var binding: FragmentEmergencyNumbersBinding
    private val viewModel: EmergencyNumbersViewModel by viewModels()
    private lateinit var emergencyAdapter: GenericAdapter<Contact>
    private lateinit var societyId: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentEmergencyNumbersBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        setupRecyclerView()
        viewModel.fetchEmergencyContacts(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Back button action.
        binding.imgBackEmergencyNumbers.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Observe the contacts flow.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.contacts.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading indicator.
                        }
                        is Resource.Success -> {
                            emergencyAdapter.data = resource.data
                        }
                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun setupRecyclerView() {
        emergencyAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_contact,  // Contact item layout resource.
            onBind = { itemView, contact, _ ->
                // Bind contact's name, designation, and mobile number.
                itemView.findViewById<TextView>(R.id.text_name_contact).text = contact.name
                itemView.findViewById<TextView>(R.id.text_flatdetails_contact).text = contact.designation
                itemView.findViewById<TextView>(R.id.text_contact_number).text = contact.mobile_number

                // Set initials (e.g. "PS") based on the contact's name.
                val initialsView = itemView.findViewById<TextView>(R.id.text_initial_letters_contact)
                initialsView.text = contact.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .joinToString("")

                // Set click listener to launch the dialer.
                itemView.findViewById<View>(R.id.call_contact).setOnClickListener {
                    val dialIntent = Intent(Intent.ACTION_DIAL)
                    dialIntent.data = Uri.parse("tel:${contact.mobile_number}")
                    startActivity(dialIntent)
                }
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        binding.rvEmergencyNumbers.layoutManager = LinearLayoutManager(requireContext())
        binding.rvEmergencyNumbers.adapter = emergencyAdapter
    }

    companion object {
        fun newInstance() = EmergencyNumbersFragment()
    }
}
