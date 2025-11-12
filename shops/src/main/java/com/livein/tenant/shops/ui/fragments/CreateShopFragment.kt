package com.livein.tenant.shops.ui.fragments

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shops.R
import com.livein.tenant.shops.databinding.FragmentCreateShopBinding
import com.livein.tenant.shops.ui.viewmodels.CreateShopViewModel
import kotlinx.coroutines.launch

class CreateShopFragment : Fragment() {

    private var _binding: FragmentCreateShopBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null
    private var selectedImageUri: Uri? = null
    private var shopType: String = "society_shop"

    private val viewModel: CreateShopViewModel by viewModels()

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            loadImagePreview(it)
        }
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement AppNavigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreateShopBinding.inflate(inflater, container, false)
        
        // Get shopType from arguments
        shopType = arguments?.getString("shopType") ?: "society_shop"
        
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupUI()
        setupClickListeners()
        observeViewModel()
    }
    
    private fun setupUI() {
        // Update button text based on shop type (determined from which fragment they came from)
        binding.btnCreateShop.text = when (shopType) {
            "society_shop" -> "Create Society Shop"
            "city_shop" -> "Create City Shop"
            else -> "Create Shop"
        }
        
        // Setup catalog type dropdown (using new catalog_types array)
        val catalogTypes = resources.getStringArray(R.array.catalog_types)
        val catalogTypeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, catalogTypes)
        binding.autoCompleteCategory.setAdapter(catalogTypeAdapter)
    }

    private fun setupClickListeners() {
        binding.imgBackCreateShop.setOnClickListener {
            navigator?.navigateTo(Destination.HomeFragment)
        }

        binding.cardImagePreview.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }

        binding.imgCancel.setOnClickListener {
            clearImageSelection()
        }

        binding.btnCreateShop.setOnClickListener {
            val shopName = binding.editTextShopName.text.toString()
            val shopLocation = binding.editTextShopLocation.text.toString()
            val phoneNumber = binding.editTextPhoneNumber.text.toString()
            val catalogType = binding.autoCompleteCategory.text.toString()
            val societyId = SharedPrefManager.getString("societyId", "")
            
            if (catalogType.isBlank()) {
                Toast.makeText(requireContext(), "Please select a catalog type", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            // Shop type is automatically determined from which fragment (Local/City) the user came from
            // It's already set in shopType variable from arguments
            viewModel.createShop(shopName, shopLocation, phoneNumber, shopType, societyId, catalogType, selectedImageUri)
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                viewModel.createShopResult.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.progressCreateShop.visibility = View.VISIBLE
                            binding.btnCreateShop.isEnabled = false
                        }

                        is Resource.Success -> {
                            binding.progressCreateShop.visibility = View.GONE
                            binding.btnCreateShop.isEnabled = true
                            // Only show success message and clear form if this is not the initial state
                            if (!viewModel.isInitialState()) {
                                Toast.makeText(requireContext(), "Shop created successfully! Awaiting approval. You can create another shop.", Toast.LENGTH_LONG).show()
                                // Clear form to allow creating multiple shops
                                clearForm()
                            }
                        }

                        is Resource.Error -> {
                            binding.progressCreateShop.visibility = View.GONE
                            binding.btnCreateShop.isEnabled = true
                            Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }
    }

    private fun loadImagePreview(uri: Uri) {
        Glide.with(this)
            .load(uri)
            .into(binding.imgShopPreview)
        
        binding.textSelectImage.visibility = View.GONE
        binding.cardCancelImg.visibility = View.VISIBLE
    }

    private fun clearImageSelection() {
        selectedImageUri = null
        binding.imgShopPreview.setImageResource(R.drawable.ic_add)
        binding.textSelectImage.visibility = View.VISIBLE
        binding.cardCancelImg.visibility = View.GONE
    }

    private fun clearForm() {
        binding.editTextShopName.text?.clear()
        binding.editTextShopLocation.text?.clear()
        binding.editTextPhoneNumber.text?.clear()
        binding.autoCompleteCategory.text?.clear()
        clearImageSelection()
        viewModel.resetState()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
