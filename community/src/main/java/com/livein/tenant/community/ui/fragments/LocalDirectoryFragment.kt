package com.livein.tenant.community.ui.fragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.databinding.FragmentLocalDirectoryBinding
import com.livein.tenant.community.ui.viewmodels.LocalDirectoryViewModel
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.community.data.model.Contact
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class LocalDirectoryFragment : Fragment() {

    private lateinit var binding: FragmentLocalDirectoryBinding
    private val viewModel: LocalDirectoryViewModel by viewModels()
    private lateinit var directoryAdapter: GenericAdapter<Contact>
    private lateinit var societyId: String

    // Store the fetched local directory data.
    private var localDirectoryData: ContactData? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentLocalDirectoryBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        setupRecyclerView()
        viewModel.fetchLocalDirectoryData(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.imgBackLocalDirectory.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.rvLocalDirectory.layoutManager = LinearLayoutManager(requireContext())

        // Observe local directory data from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.localDirectoryData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally display a loading indicator.
                        }
                        is Resource.Success -> {
                            localDirectoryData = resource.data
                            addChips()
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
        directoryAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_contact,
            onBind = { itemView, contact, _ ->
                val textName = itemView.findViewById<TextView>(R.id.text_name_contact)
                val textDesignation = itemView.findViewById<TextView>(R.id.text_flatdetails_contact)
                val textMobile = itemView.findViewById<TextView>(R.id.text_contact_number)
                textName.text = contact.name
                textDesignation.text = contact.designation
                textMobile.text = contact.mobile_number

                // Set initials.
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
        binding.rvLocalDirectory.adapter = directoryAdapter
    }

    private fun addChips() {
        binding.chipGroupLocalDirectory.removeAllViews()
        localDirectoryData?.let { data ->
            data.categoryKeys.forEachIndexed { index, key ->
                val category = data.categories[key]
                if (category != null) {
                    val chip = Chip(requireContext()).apply {
                        text = category.category_name
                        isCheckable = true
                        isCheckedIconVisible = false
                        tag = key
                    }
                    binding.chipGroupLocalDirectory.addView(chip)
                    if (index == 0) {
                        chip.isChecked = true
                        updateContactsForCategory(key)
                    }
                }
            }
            binding.chipGroupLocalDirectory.setOnCheckedChangeListener { group, checkedId ->
                val selectedChip = group.findViewById<Chip>(checkedId)
                if (selectedChip != null && selectedChip.isChecked) {
                    val key = selectedChip.tag as? String
                    if (key != null) {
                        updateContactsForCategory(key)
                    }
                }
            }
        }
    }

    private fun updateContactsForCategory(key: String) {
        localDirectoryData?.categories?.get(key)?.let { category ->
            directoryAdapter.data = category.contacts.values.toList()
        }
    }

    companion object {
        fun newInstance(): LocalDirectoryFragment = LocalDirectoryFragment()
    }
}
