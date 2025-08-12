package com.livein.tenant.community.ui.fragments

import android.app.AlertDialog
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
import com.google.android.material.transition.MaterialSharedAxis
import com.livein.tenant.community.R
import com.livein.tenant.community.data.model.VehicleEntry
import com.livein.tenant.community.data.model.VehicleEntriesData
import com.livein.tenant.community.databinding.FragmentVehiclesParkedBinding
import com.livein.tenant.community.ui.viewmodels.VehiclesParkedViewModel
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shared.adapters.GenericAdapter
import com.livein.tenant.core.utils.Resource
import kotlinx.coroutines.launch

class VehiclesParkedFragment : Fragment() {

    private lateinit var binding: FragmentVehiclesParkedBinding
    private val viewModel: VehiclesParkedViewModel by viewModels()
    private lateinit var vehicleAdapter: GenericAdapter<VehicleEntry>
    private lateinit var societyId: String


    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentVehiclesParkedBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        viewModel.fetchVehicleEntries(societyId)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Set up text views for counts.
        binding.textNoOfEntries.text = ""
        binding.textNoOfParked.text = ""
        binding.textNoOfExits.text = ""

        // Observe vehicle entries data.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.vehicleEntriesData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally show a loading indicator.
                        }
                        is Resource.Success -> {
                            val data: VehicleEntriesData = resource.data
                            binding.textNoOfEntries.text = data.totalEntries.toString()
                            binding.textNoOfParked.text = data.parkedCount.toString()
                            binding.textNoOfExits.text = data.exitedCount.toString()
                            setupRecyclerView(data.entries)
                        }
                        is Resource.Error -> {
                            Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    private fun setupRecyclerView(vehicleEntries: List<VehicleEntry>) {
        vehicleAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_vehicle,
            onBind = { itemView, vehicleEntry, _ ->
                val textNoPlate = itemView.findViewById<TextView>(R.id.text_vehicleNoPlate)
                val textEntryTimeAndGate = itemView.findViewById<TextView>(R.id.text_entrytime_and_gate)
                val textParkingStatus = itemView.findViewById<TextView>(R.id.text_parkingStatus)
                val detailsCard = itemView.findViewById<View>(R.id.card_show_vehicle_info)

                textNoPlate.text = vehicleEntry.vehicleNoPlate
                textEntryTimeAndGate.text = "Entry: ${vehicleEntry.entryTime} ${vehicleEntry.entryGate}"
                textParkingStatus.text = vehicleEntry.status

                detailsCard.setOnClickListener {
                    showDetailsPopup(vehicleEntry)
                }
            },
            onItemClick = { /* Optional: handle item clicks */ }
        )
        binding.rvVehicles.layoutManager = LinearLayoutManager(requireContext())
        binding.rvVehicles.adapter = vehicleAdapter
        vehicleAdapter.data = vehicleEntries
    }

    private fun updateParkingStatus(vehicleId: String) {
        viewModel.updateVehicleStatus(societyId, vehicleId, "Exited") { result ->
            when(result) {
                is Resource.Success -> {
                    Toast.makeText(requireContext(), "Status updated to 'Exited'", Toast.LENGTH_SHORT).show()
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), "Failed: ${result.message}", Toast.LENGTH_SHORT).show()
                }
                else -> { }
            }
        }
    }

    private fun showDetailsPopup(vehicleEntry: VehicleEntry) {
        val dialog = AlertDialog.Builder(requireContext()).create()
        val dialogView = layoutInflater.inflate(R.layout.dialog_vehicle_details, null)
        val textDriverName = dialogView.findViewById<TextView>(R.id.text_driverName)
        val textDriverContact = dialogView.findViewById<TextView>(R.id.text_driverContact)
        val textEntryDate = dialogView.findViewById<TextView>(R.id.text_entryDate)
        val textVehicleType = dialogView.findViewById<TextView>(R.id.text_vehicleType)

        textDriverName.text = vehicleEntry.driverName
        textDriverContact.text = vehicleEntry.driverContact
        textEntryDate.text = "Entry Date: ${vehicleEntry.entryDate}"
        textVehicleType.text = "Vehicle Type: ${vehicleEntry.vehicleType}"

        dialog.setView(dialogView)
        dialog.setButton(AlertDialog.BUTTON_POSITIVE, "Close") { d, _ -> d.dismiss() }
        dialog.show()
    }

    companion object {
        fun newInstance(): VehiclesParkedFragment = VehiclesParkedFragment()
    }
}
