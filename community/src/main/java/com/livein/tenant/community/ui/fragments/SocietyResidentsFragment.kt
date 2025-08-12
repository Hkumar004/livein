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
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.Resident
import com.livein.tenant.community.data.model.SocietyResidentsData
import com.livein.tenant.community.databinding.FragmentSocietyResidentsBinding
import com.livein.tenant.community.ui.viewmodels.SocietyResidentsViewModel
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shared.adapters.GenericAdapter
import kotlinx.coroutines.launch

class SocietyResidentsFragment : Fragment() {

    private lateinit var binding: FragmentSocietyResidentsBinding
    private val viewModel: SocietyResidentsViewModel by viewModels()
    private lateinit var residentsAdapter: GenericAdapter<Resident>
    private lateinit var societyId: String

    // This variable holds the fetched data (residents and blocks).
    private var residentsData: SocietyResidentsData? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        binding = FragmentSocietyResidentsBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        setupRecyclerView()
        viewModel.fetchSocietyResidents(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.imgBackSocietyResidents.setOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        binding.rvSocietyResidents.layoutManager = LinearLayoutManager(requireContext())

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.residentsData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading indicator.
                        }
                        is Resource.Success -> {
                            residentsData = resource.data
                            addChips() // Create dynamic chips for each block.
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
        residentsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_contact,
            onBind = { itemView, resident, _ ->
                val textName = itemView.findViewById<TextView>(R.id.text_name_contact)
                val textBlock = itemView.findViewById<TextView>(R.id.text_flatdetails_contact)
                val textMobile = itemView.findViewById<TextView>(R.id.text_contact_number)
                textName.text = resident.name
                textBlock.text = resident.block
                textMobile.text = resident.contact_no

                val initialsView = itemView.findViewById<TextView>(R.id.text_initial_letters_contact)
                initialsView.text = resident.name.split(" ")
                    .mapNotNull { it.firstOrNull()?.toString() }
                    .joinToString("")

                val callButton = itemView.findViewById<CardView>(R.id.call_contact)
                callButton.setOnClickListener {
                    val dialIntent = Intent(Intent.ACTION_DIAL)
                    dialIntent.data = Uri.parse("tel:${resident.contact_no}")
                    startActivity(dialIntent)
                }
            },
            onItemClick = { /* Optionally handle item clicks */ }
        )
        binding.rvSocietyResidents.adapter = residentsAdapter
    }

    private fun addChips() {
        binding.chipGroupSocietyResidents.removeAllViews()
        residentsData?.let { data ->
            data.blocks.forEachIndexed { index, block ->
                val chip = Chip(requireContext()).apply {
                    text = block
                    isCheckable = true
                    isCheckedIconVisible = false
                    tag = block
                }
                binding.chipGroupSocietyResidents.addView(chip)
                if (index == 0) {
                    chip.isChecked = true
                    updateResidentsForBlock(block)
                }
            }
            binding.chipGroupSocietyResidents.setOnCheckedChangeListener { group, checkedId ->
                val selectedChip = group.findViewById<Chip>(checkedId)
                if (selectedChip != null && selectedChip.isChecked) {
                    val block = selectedChip.tag as? String
                    if (block != null) {
                        updateResidentsForBlock(block)
                    }
                }
            }
        }
    }

    private fun updateResidentsForBlock(block: String) {
        residentsData?.let { data ->
            val filteredResidents = data.residents.filter { it.block == block }
            residentsAdapter.data = filteredResidents
        }
    }

    companion object {
        fun newInstance(): SocietyResidentsFragment = SocietyResidentsFragment()
    }
}
