package com.livein.tenant.community.ui.fragments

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
import com.google.android.material.chip.Chip
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.ContactData
import com.livein.tenant.community.databinding.FragmentDailyHelpBinding
import com.livein.tenant.community.ui.viewmodels.DailyHelpViewModel
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class DailyHelpFragment : Fragment() {

    private lateinit var binding: FragmentDailyHelpBinding
    private val viewModel: DailyHelpViewModel by viewModels()
    private lateinit var contactsAdapter: GenericAdapter<com.livein.tenant.community.data.model.Contact>
    private var contactData: ContactData? = null
    private lateinit var societyId: String

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentDailyHelpBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        setupRecyclerView()
        viewModel.fetchDailyHelpData(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.imgBackDailyHelp.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        // Observe the daily help data from the ViewModel.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.contactData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading indicator.
                        }
                        is Resource.Success -> {
                            contactData = resource.data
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
        contactsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_contact,
            onBind = { itemView, contact, _ ->
                // Bind contact details.
                itemView.findViewById<TextView>(R.id.text_name_contact).text = contact.name
                itemView.findViewById<TextView>(R.id.text_flatdetails_contact).text = contact.designation
                itemView.findViewById<TextView>(R.id.text_contact_number).text = contact.mobile_number

                // Set initials.
                val initialsView = itemView.findViewById<TextView>(R.id.text_initial_letters_contact)
                initialsView.text = contact.name.split(" ").mapNotNull { it.firstOrNull()?.toString() }.joinToString("")

                // Set up call action.
                itemView.findViewById<View>(R.id.call_contact).setOnClickListener {
                    val dialIntent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                        data = Uri.parse("tel:${contact.mobile_number}")
                    }
                    startActivity(dialIntent)
                }
            },
            onItemClick = { /* Optionally handle contact item clicks */ }
        )
        binding.rvDailyHelp.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDailyHelp.adapter = contactsAdapter
    }

    private fun addChips() {
        binding.chipGroupDailyHelp.removeAllViews()
        contactData?.let { data ->
            data.categoryKeys.forEachIndexed { index, key ->
                val category = data.categories[key]
                if (category != null) {
                    val chip = Chip(requireContext()).apply {
                        text = category.category_name
                        isCheckable = true
                        isCheckedIconVisible = false
                        tag = key
                    }
                    binding.chipGroupDailyHelp.addView(chip)
                    if (index == 0) {
                        chip.isChecked = true
                        updateContactsForCategory(key)
                    }
                }
            }
            binding.chipGroupDailyHelp.setOnCheckedChangeListener { group, checkedId ->
                val selectedChip = group.findViewById<Chip>(checkedId)
                if (selectedChip != null && selectedChip.isChecked) {
                    val categoryKey = selectedChip.tag as? String
                    if (categoryKey != null) {
                        updateContactsForCategory(categoryKey)
                    }
                }
            }
        }
    }

    private fun updateContactsForCategory(categoryKey: String) {
        contactData?.categories?.get(categoryKey)?.let { category ->
            contactsAdapter.data = category.contacts.values.toList()
        }
    }

    companion object {
        fun newInstance(): DailyHelpFragment = DailyHelpFragment()
    }
}
