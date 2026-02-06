package com.livein.tenant.account.ui.fragments

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ProgressBar
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.account.R
import com.livein.tenant.account.databinding.FragmentAccountSetupBinding
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.database.FirebaseDatabaseManager
import com.livein.tenant.firebase.messaging.FCMTokenManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class AccountSetupFragment : Fragment() {

    private lateinit var binding: FragmentAccountSetupBinding
    private lateinit var navigator: AppNavigator
    private var selectedSocietyId: String = "None"
    private var selectedBlock: String = "None"
    // selectedFileName removed - document upload no longer required
    private lateinit var sharedPref: SharedPreferences
    private var isProfileCreated: Boolean = false
    lateinit var progressBar: ProgressBar

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement Navigator")
        }
    }

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        binding = FragmentAccountSetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPref = this.requireActivity().getSharedPreferences("pref", Context.MODE_PRIVATE)
        isProfileCreated = sharedPref.getBoolean("isProfileCreated", false)
        val options = resources.getStringArray(R.array.you_are_options)
        val youAreAdapter =
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, options)
        binding.dropdownYouAre.setAdapter(youAreAdapter)
        // setupFileSelector() removed - document upload no longer required
        setupRoleDropdownListener()
        fetchSocieties()
        setupCreateProfileButton()
    }

    // setupFileSelector() method removed - document upload no longer required

    private fun setupRoleDropdownListener() {
        binding.dropdownYouAre.setOnItemClickListener { _, _, position, _ ->
            val options = resources.getStringArray(R.array.you_are_options)
            val selectedRole = options[position]
            val isChef = selectedRole.equals("Chef", ignoreCase = true)

            // Show/hide tenant fields (Block, Apartment)
            val tenantFieldsVisible = if (isChef) View.GONE else View.VISIBLE
            binding.textFlatHouseDetails.visibility = tenantFieldsVisible
            binding.textBlockBuildingInputLayout.visibility = tenantFieldsVisible
            binding.textHouseNo.visibility = tenantFieldsVisible
            binding.textHouseInputLayout.visibility = tenantFieldsVisible

            // Show/hide chef fields (Kitchen Name, Specialty)
            val chefFieldsVisible = if (isChef) View.VISIBLE else View.GONE
            binding.textKitchenName.visibility = chefFieldsVisible
            binding.textKitchenNameInputLayout.visibility = chefFieldsVisible
            binding.textSpecialty.visibility = chefFieldsVisible
            binding.textSpecialtyInputLayout.visibility = chefFieldsVisible
        }
    }

    private fun fetchSocieties() {
        // Show loading indicator for society dropdown
        binding.progressSociety.visibility = View.VISIBLE
        binding.dropdownSocietyName.isEnabled = false
        binding.dropdownSocietyName.setText("Loading...", false) // Show loading text
        binding.textSocietyNameInputLayout.hint = "Loading societies..."

        CoroutineScope(Dispatchers.IO).launch {
            val path = "societies"
            val snapshot = FirebaseDatabase.getInstance().getReference(path).get().await()
            val data = snapshot.value

            withContext(Dispatchers.Main) {
                // Hide loading indicator
                binding.progressSociety.visibility = View.GONE
                binding.textSocietyNameInputLayout.hint = "Select Society"

                if (data is Map<*, *>) {
                    val societies =
                            data.mapNotNull {
                                val id = it.key as? String
                                val society = it.value as? Map<*, *>
                                val name = society?.get("name") as? String
                                if (id != null && name != null) id to name else null
                            }
                    Log.d(TAG, "fetchSocieties: ${societies.toString()}")
                    populateSocietyDropdown(societies)
                    // Enable dropdown after data is loaded
                    binding.dropdownSocietyName.isEnabled = true
                    binding.dropdownSocietyName.setText("", false) // Clear loading text
                } else {
                    // Enable dropdown even if no data (to show error state)
                    binding.dropdownSocietyName.isEnabled = true
                    binding.dropdownSocietyName.setText("", false) // Clear loading text
                }
            }
        }
    }

    private fun fetchBlocks(societyId: String) {
        // Show loading indicator for block dropdown
        binding.progressBlock.visibility = View.VISIBLE
        binding.dropdownBlockBuilding.isEnabled = false
        binding.dropdownBlockBuilding.setText("Loading...", false) // Show loading text
        binding.textBlockBuildingInputLayout.hint = "Loading blocks..."

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val path = "societies/$societyId/blocks"
                val snapshot = FirebaseDatabase.getInstance().getReference(path).get().await()
                val data = snapshot.value

                withContext(Dispatchers.Main) {
                    // Hide loading indicator
                    binding.progressBlock.visibility = View.GONE
                    binding.textBlockBuildingInputLayout.hint = "Select Block / Building"

                    // Handle the data as a Map instead of List
                    if (data is Map<*, *>) {
                        // Extract values and filter strings
                        val blocks = data.values.filterIsInstance<String>()
                        Log.d(TAG, "Fetched blocks: $blocks")
                        populateBlocksDropdown(blocks)
                        // Enable dropdown after data is loaded
                        binding.dropdownBlockBuilding.isEnabled = true
                        binding.dropdownBlockBuilding.setText("", false) // Clear loading text
                    } else {
                        Log.w(TAG, "Blocks data is not in expected format")
                        // Enable dropdown even if no data
                        binding.dropdownBlockBuilding.isEnabled = true
                        binding.dropdownBlockBuilding.setText("", false) // Clear loading text
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching blocks", e)
                withContext(Dispatchers.Main) {
                    // Hide loading indicator on error
                    binding.progressBlock.visibility = View.GONE
                    binding.textBlockBuildingInputLayout.hint = "Select Block / Building"
                    // Enable dropdown even on error
                    binding.dropdownBlockBuilding.isEnabled = true
                    binding.dropdownBlockBuilding.setText("", false) // Clear loading text
                }
            }
        }
    }

    private fun populateBlocksDropdown(blocks: List<String>) {
        val safeContext = context ?: return
        val adapter = ArrayAdapter(safeContext, android.R.layout.simple_dropdown_item_1line, blocks)
        binding.dropdownBlockBuilding.setAdapter(adapter)

        binding.dropdownBlockBuilding.setOnItemClickListener { _, _, position, _ ->
            binding.dropdownBlockBuilding.setText(blocks[position], false)
            selectedBlock = blocks[position]
        }
    }

    private fun populateSocietyDropdown(societies: List<Pair<String, String>>) {
        val safeContext = context ?: return
        val societyNames = societies.map { it.second } // Extract only the names for the dropdown
        val adapter =
                ArrayAdapter(safeContext, android.R.layout.simple_dropdown_item_1line, societyNames)
        binding.dropdownSocietyName.setAdapter(adapter)

        binding.dropdownSocietyName.setOnItemClickListener { _, _, position, _ ->
            val selectedSociety = societies[position]
            binding.dropdownSocietyName.setText(selectedSociety.second, false) // Display name
            selectedSocietyId = selectedSociety.first // Save selected society ID
            fetchBlocks(selectedSocietyId)
            Log.d(TAG, "Selected Society ID: ${selectedSociety.first}") // Log ID for further use
        }
    }

    private fun setupCreateProfileButton() {
        val safeContext = context ?: return
        binding.btnCreateProfile.setOnClickListener {
            progressBar =
                    ProgressBar(safeContext).apply {
                        id = View.generateViewId() // Optional, helps if debugging constraints
                        layoutParams =
                                ConstraintLayout.LayoutParams(
                                                ConstraintLayout.LayoutParams.WRAP_CONTENT,
                                                ConstraintLayout.LayoutParams.WRAP_CONTENT
                                        )
                                        .apply {
                                            // Center horizontally and vertically in
                                            // ConstraintLayout
                                            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                                            endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                                            topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                                            bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                                        }
                    }
            binding.constraintLayoutAccSetup.addView(progressBar)

            val societyName = binding.dropdownSocietyName.text.toString()
            val contactNo = binding.editTextContact.text.toString()
            val email = FirebaseAuth.getInstance().currentUser?.email
            val blockName = binding.dropdownBlockBuilding.text.toString()
            val houseNo = binding.editTextHouse.text.toString()
            val name = binding.textFullName.text.toString()
            val roleSelection = binding.dropdownYouAre.text.toString()
            val normalizedRole =
                    when (roleSelection.trim()) {
                        "User" -> "tenant" // UI shows "User" but database stores as "tenant"
                        "Tenant" -> "tenant" // Keep backward compatibility
                        "Shop Owner" -> "shop_owner"
                        "Chef" -> "chef"
                        "Homemaker" -> "homemaker"
                        "Delivery Partner" -> "delivery_partner"
                        else -> roleSelection.trim().lowercase()
                    }
            val requestDate =
                    java.time.LocalDate.now()
                            .format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"))
            // Tenant and Chef roles are auto-approved, Shop Owner requires approval
            val status =
                    when (normalizedRole) {
                        "tenant", "chef", "homemaker", "delivery_partner" -> "Approved"
                        else -> "Pending"
                    }

            // Get chef-specific fields if role is chef
            val kitchenName =
                    if (normalizedRole == "chef") {
                        binding.editTextKitchenName?.text?.toString()?.trim() ?: ""
                    } else null
            val specialty =
                    if (normalizedRole == "chef") {
                        binding.editTextSpecialty?.text?.toString()?.trim() ?: ""
                    } else null
            val societyId = selectedSocietyId // Replace with actual logic to fetch ID if needed

            // Validation: Chef needs kitchen name and specialty, others need block/flat
            val isValid =
                    when (normalizedRole) {
                        "chef" -> {
                            societyName.isNotEmpty() &&
                                    email != null &&
                                    selectedSocietyId != "None" &&
                                    kitchenName?.isNotEmpty() == true &&
                                    specialty?.isNotEmpty() == true
                        }
                        "homemaker", "delivery_partner" -> {
                            societyName.isNotEmpty() &&
                                    email != null &&
                                    selectedSocietyId != "None" &&
                                    blockName.isNotEmpty() &&
                                    houseNo.isNotEmpty()
                        }
                        else -> {
                            societyName.isNotEmpty() &&
                                    email != null &&
                                    selectedSocietyId != "None" &&
                                    blockName.isNotEmpty() &&
                                    houseNo.isNotEmpty()
                        }
                    }

            if (isValid) {
                uploadDataToFirebase(
                        societyName,
                        contactNo,
                        email!!, // Safe to use !! since we validated email != null above
                        blockName,
                        houseNo,
                        name,
                        normalizedRole,
                        requestDate,
                        status,
                        societyId,
                        kitchenName,
                        specialty
                )
            } else {
                // Show error or handle missing data
                binding.textView5.text = "Please fill all required details"
                binding.textView5.visibility = View.VISIBLE
            }
        }
    }

    private fun uploadDataToFirebase(
            societyName: String,
            contactNo: String,
            email: String,
            blockName: String,
            houseNo: String,
            name: String,
            role: String,
            requestDate: String,
            status: String,
            societyId: String,
            kitchenName: String? = null,
            specialty: String? = null
    ) {
        val safeContext = context ?: return

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Prepare data to upload (without document_url)
                val baseData =
                        mutableMapOf<String, Any>(
                                "societyName" to societyName,
                                "contact_no" to contactNo,
                                "email" to email,
                                "name" to name,
                                "role" to role,
                                "userType" to
                                        role, // Add userType field for consistency (same as role)
                                "request_date" to requestDate,
                                "status" to status,
                                "societyId" to societyId
                        )

                // Add role-specific fields
                if (role == "chef") {
                    kitchenName?.let { baseData["kitchenName"] = it }
                    specialty?.let { baseData["specialty"] = it }
                    baseData["isAvailable"] = true
                } else {
                    baseData["block"] = blockName
                    baseData["apartment_no"] = houseNo
                }

                val tenantData = baseData.toMap()

                // Save data in Firebase Realtime Database
                val currentUserUid = FirebaseAuth.getInstance().currentUser?.uid
                if (currentUserUid == null) {
                    throw Exception("User not authenticated")
                }
                val path = "users/$currentUserUid"
                FirebaseDatabaseManager.writeData(path, tenantData)

                withContext(Dispatchers.Main) {
                    // Save basic status flags
                    SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_PROFILE_CREATED, true)

                    // CRITICAL: Save all user data to SharedPreferences
                    // This ensures the app can display correct UI immediately without re-fetching
                    SharedPrefManager.putString(SharedPrefManager.KEY_USER_ID, currentUserUid)
                    SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_ID, societyId)
                    SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_NAME, societyName)
                    SharedPrefManager.putString(SharedPrefManager.KEY_USER_NAME, name)
                    SharedPrefManager.putString(SharedPrefManager.KEY_ROLE, role)
                    SharedPrefManager.putString(SharedPrefManager.KEY_CONTACT_NO, contactNo)

                    // For chefs, flatDetails is empty; for tenants, use block + houseNo
                    val flatDetailsValue = if (role == "chef") "" else (blockName + " - $houseNo")
                    SharedPrefManager.putString(
                            SharedPrefManager.KEY_FLAT_DETAILS,
                            flatDetailsValue
                    )

                    // If status is Approved, mark as verified
                    if (status.equals("Approved", ignoreCase = true)) {
                        SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_USER_VERIFIED, true)
                    } else {
                        SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_USER_VERIFIED, false)
                    }

                    // Register for FCM notifications
                    if (societyId.isNotEmpty() && currentUserUid.isNotEmpty()) {
                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                FCMTokenManager.subscribeToSocietyTopic(societyId)
                                FCMTokenManager.generateAndSaveToken(societyId, currentUserUid)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error registering FCM token", e)
                            }
                        }
                    }

                    binding.constraintLayoutAccSetup.removeView(progressBar)

                    // Role-based navigation instead of logout
                    if (SharedPrefManager.isUserVerified()) {
                        when (role) {
                            "homemaker" -> navigator.navigateTo(Destination.HomemakerHomeFragment)
                            "delivery_partner" ->
                                    navigator.navigateTo(Destination.DeliveryPartnerHomeFragment)
                            "tenant" -> navigator.navigateTo(Destination.LocalShops)
                            else -> navigator.navigateTo(Destination.LocalShops)
                        }
                    } else {
                        // If not approved (e.g. Shop Owner), go to approval screen
                        navigator.navigateTo(Destination.AccountApprovalFragment)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error uploading data: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    binding.textView5.text = "Registration failed: ${e.message}"
                    binding.textView5.visibility = View.VISIBLE
                    binding.constraintLayoutAccSetup.removeView(progressBar)
                }
            }
        }
    }

    // onActivityResult() method removed - document upload no longer required
    companion object {
        // FILE_PICKER_REQUEST_CODE removed - document upload no longer required
        private const val TAG = "AccountSetupFragment"
        fun newInstance(): AccountSetupFragment = AccountSetupFragment()
    }
}
