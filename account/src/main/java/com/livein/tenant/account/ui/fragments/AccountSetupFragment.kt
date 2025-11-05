package com.livein.tenant.account.ui.fragments

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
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
import com.google.firebase.storage.FirebaseStorage
import com.livein.tenant.account.R
import com.livein.tenant.account.databinding.FragmentAccountSetupBinding
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.database.FirebaseDatabaseManager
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
    private var selectedFileName: String? = null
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
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAccountSetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedPref = this.requireActivity().getSharedPreferences("pref", Context.MODE_PRIVATE)
        isProfileCreated = sharedPref.getBoolean("isProfileCreated",false)
        val options = resources.getStringArray(R.array.you_are_options)
        val youAreAdapter =
            ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, options)
        binding.dropdownYouAre.setAdapter(youAreAdapter)
        setupFileSelector()
        fetchSocieties()
        setupCreateProfileButton()
    }

    private fun setupFileSelector() {
        val fileSelectorListener = {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*" // Adjust the MIME type as needed (e.g., "application/pdf")
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
            }
            startActivityForResult(intent, FILE_PICKER_REQUEST_CODE)

        }

        // Attach listener to all relevant views
        binding.textView3.setOnClickListener { fileSelectorListener() }
        binding.textView4.setOnClickListener { fileSelectorListener() }
        binding.imageView.setOnClickListener { fileSelectorListener() }
    }

    private fun fetchSocieties() {
        CoroutineScope(Dispatchers.IO).launch {
            val path = "societies"
            val snapshot = FirebaseDatabase.getInstance().getReference(path).get().await()
            val data = snapshot.value

            withContext(Dispatchers.Main) {
                if (data is Map<*, *>) {
                    val societies = data.mapNotNull {
                        val id = it.key as? String
                        val society = it.value as? Map<*, *>
                        val name = society?.get("name") as? String
                        if (id != null && name != null) id to name else null
                    }
                    Log.d(TAG, "fetchSocieties: ${societies.toString()}")
                    populateSocietyDropdown(societies)
                }
            }
        }
    }

    private fun fetchBlocks(societyId: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val path = "societies/$societyId/blocks"
                val snapshot = FirebaseDatabase.getInstance().getReference(path).get().await()
                val data = snapshot.value

                withContext(Dispatchers.Main) {
                    // Handle the data as a Map instead of List
                    if (data is Map<*, *>) {
                        // Extract values and filter strings
                        val blocks = data.values.filterIsInstance<String>()
                        Log.d(TAG, "Fetched blocks: $blocks")
                        populateBlocksDropdown(blocks)
                    } else {
                        Log.w(TAG, "Blocks data is not in expected format")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching blocks", e)
            }
        }
    }

    private fun populateBlocksDropdown(blocks: List<String>) {
        val safeContext = context ?: return
        val adapter = ArrayAdapter(
            safeContext,
            android.R.layout.simple_dropdown_item_1line,
            blocks
        )
        binding.dropdownBlockBuilding.setAdapter(adapter)



        binding.dropdownBlockBuilding.setOnItemClickListener { _, _, position, _ ->
            binding.dropdownBlockBuilding.setText(blocks[position], false)
            selectedBlock = blocks[position]
        }
    }


    private fun populateSocietyDropdown(societies: List<Pair<String, String>>) {
        val safeContext = context ?: return
        val societyNames = societies.map { it.second } // Extract only the names for the dropdown
        val adapter = ArrayAdapter(
            safeContext,
            android.R.layout.simple_dropdown_item_1line,
            societyNames
        )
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

            progressBar = ProgressBar(safeContext).apply {
                id = View.generateViewId() // Optional, helps if debugging constraints
                layoutParams = ConstraintLayout.LayoutParams(
                    ConstraintLayout.LayoutParams.WRAP_CONTENT,
                    ConstraintLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    // Center horizontally and vertically in ConstraintLayout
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
            val normalizedRole = when (roleSelection.trim()) {
                "Tenant" -> "tenant"
                "Admin" -> "admin"
                "Shop Owner" -> "shop_owner"
                else -> roleSelection.trim().lowercase()
            }
            val requestDate = java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy"))
            val status = if (normalizedRole == "tenant") "Approved" else "pending"
            val societyId = selectedSocietyId // Replace with actual logic to fetch ID if needed

            if (societyName.isNotEmpty() && selectedFileName != null && email != null && selectedSocietyId != "None") {
                uploadDataToFirebase(
                    societyName,
                    contactNo,
                    email,
                    blockName,
                    houseNo,
                    name,
                    normalizedRole,
                    requestDate,
                    status,
                    societyId
                )
            } else {
                // Show error or handle missing data
                binding.textView5.text = "Please select file and fill all  details"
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
        societyId: String
    ) {
        val safeContext = context ?: return
        selectedFileName?.let { fileUriString ->
            val fileUri = Uri.parse(fileUriString)
            safeContext.contentResolver.takePersistableUriPermission(
                fileUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val storageRef =
                FirebaseStorage.getInstance().reference.child("documents/${fileUri.lastPathSegment ?: "file"}")

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    // Upload document to Firebase Storage
                    val uploadTask = storageRef.putFile(fileUri).await()
                    val documentUrl = uploadTask.storage.downloadUrl.await().toString()

                    // Prepare data to upload
                    val tenantData = mapOf(
                        "societyName" to societyName,
                        "contact_no" to contactNo,
                        "email" to email,
                        "block" to blockName,
                        "apartment_no" to houseNo,
                        "name" to name,
                        "role" to role,
                        "request_date" to requestDate,
                        "status" to status,
                        "societyId" to societyId,
                        "document_url" to documentUrl
                    )

                    // Save data in Firebase Realtime Database
                    val currentUserUid = FirebaseAuth.getInstance().currentUser?.uid
                    val path = "users/$currentUserUid"
                    FirebaseDatabaseManager.writeData(path, tenantData)

                    withContext(Dispatchers.Main) {
                        val editor = sharedPref.edit()
                        editor.putBoolean("isProfileCreated", true)
                        editor.apply()

                        SharedPrefManager.putString("societyId",societyId)
                        SharedPrefManager.putString("userName",name)
                        SharedPrefManager.putString("flatDetails",blockName +" - $houseNo")
                        SharedPrefManager.putString("contactNo",contactNo)

                        binding.constraintLayoutAccSetup.removeView(progressBar)
                        navigator.navigateTo(Destination.AccountApprovalFragment)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error uploading document or data: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.textView5.text = "Upload failed: ${e.message}"
                    }
                }
            }
        } ?: run {
            // Show error or handle missing file
            binding.textView5.text = "File not selected or invalid"
        }
    }


    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_PICKER_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            data?.data?.let { uri ->
                // Take persistable permission only if available
                requireActivity().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                selectedFileName = uri.toString()
                binding.textView5.text = uri.lastPathSegment ?: "Selected File"
            } ?: run {
                binding.textView5.text = "File not selected or invalid"
            }
        }
    }
    companion object {
        private const val FILE_PICKER_REQUEST_CODE = 101
        private const val TAG = "AccountSetupFragment"
        fun newInstance(): AccountSetupFragment = AccountSetupFragment()
    }
}
