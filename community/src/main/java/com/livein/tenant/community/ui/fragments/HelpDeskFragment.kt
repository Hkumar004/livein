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
import com.livein.tenant.community.databinding.FragmentHelpDeskBinding
import com.livein.tenant.community.ui.viewmodels.HelpDeskViewModel
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class HelpDeskFragment : Fragment() {

    private lateinit var binding: FragmentHelpDeskBinding
    private val viewModel: HelpDeskViewModel by viewModels()
    private lateinit var contactsAdapter: GenericAdapter<Contact>
    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentHelpDeskBinding.inflate(inflater, container, false)
        userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        societyId = SharedPrefManager.getString("societyId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        setupRecyclerView()
        viewModel.fetchHelpDeskContacts(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.imgBackHelpDesk.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Observe the contacts flow from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.contacts.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading indicator.
                        }
                        is Resource.Success -> {
                            contactsAdapter.data = resource.data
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
        contactsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_contact,
            onBind = { itemView, contact, _ ->
                // Bind contact data to the item view.
                itemView.findViewById<TextView>(R.id.text_name_contact).text = contact.name
                itemView.findViewById<TextView>(R.id.text_flatdetails_contact).text = contact.designation
                itemView.findViewById<TextView>(R.id.text_contact_number).text = contact.mobile_number

                // Display initials in a dedicated TextView.
                val initialsView = itemView.findViewById<TextView>(R.id.text_initial_letters_contact)
                initialsView.text = contact.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .joinToString("")

                // Set call button click listener.
                itemView.findViewById<View>(R.id.call_contact).setOnClickListener {
                    val dialIntent = Intent(Intent.ACTION_DIAL)
                    dialIntent.data = Uri.parse("tel:${contact.mobile_number}")
                    startActivity(dialIntent)
                }
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        binding.rvHelpDesk.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHelpDesk.adapter = contactsAdapter
    }

    companion object {
        fun newInstance(): HelpDeskFragment = HelpDeskFragment()
    }
}
