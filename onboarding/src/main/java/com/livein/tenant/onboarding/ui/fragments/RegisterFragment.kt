package com.livein.tenant.onboarding.ui.fragments

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.firebase.auth.FirebaseAuthManager
import com.livein.tenant.onboarding.databinding.FragmentRegisterBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class RegisterFragment : Fragment() {

    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private var navigator: AppNavigator? = null

    // Remove deprecated one-tap fields.
    // Instead, use Credential Manager.
    private lateinit var credentialManager: CredentialManager
    private lateinit var firebaseAuth: FirebaseAuth
    private var isProfileCreated: Boolean = false

    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement Navigator")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        firebaseAuth = FirebaseAuth.getInstance()
        isProfileCreated = SharedPrefManager.isProfileCreated()
        // Initialize Credential Manager
        credentialManager = CredentialManager.create(requireContext())

        // Setup role dropdown
        val roles = arrayOf("Tenant", "Homemaker", "Delivery Partner")
        val adapter = android.widget.ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, roles)
        binding.dropdownRegisterRole.setAdapter(adapter)
        binding.dropdownRegisterRole.setText(roles[0], false) // Default to Tenant

        // Handle registration logic
        binding.buttonRegister.setOnClickListener {
            val email = binding.textMailLogin.text.toString().trim()
            val password = binding.textPassLogin.text.toString().trim()
            val selectedRole = when (binding.dropdownRegisterRole.text.toString()) {
                "Homemaker" -> "homemaker"
                "Delivery Partner" -> "delivery_partner"
                else -> "tenant"
            }

            if (email.isEmpty() || password.isEmpty()) {
                Snackbar.make(binding.root, "Please fill in all fields", Snackbar.LENGTH_SHORT)
                    .show()
            } else {
                registerUser(email, password, selectedRole)
            }
        }

        // Redirect to Privacy Policy URL
        binding.textPrivacypageRedirect.setOnClickListener {
            val url = "https://sites.google.com/view/liveintenant/privacy-policy"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse(url)
            }
            startActivity(intent)
        }

        // Handle Google Sign-In using Credential Manager
        binding.registerbtnSigninGoogle.setOnClickListener {
            lifecycleScope.launch { signInWithGoogle() }
        }
    }

    private suspend fun signInWithGoogle() {
        try {
            // Create a Google ID option with your server client ID.
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId("626948946882-n4a0obur57v8e0slovtusuve1uqiuntd.apps.googleusercontent.com")
                .setFilterByAuthorizedAccounts(false)  // Allow new users
                .setAutoSelectEnabled(true)            // Enable one-tap
                .build()

            // Build the credential request using the Google option.
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialResponse: GetCredentialResponse = credentialManager.getCredential(
                request = request,
                context = requireContext()
            )

            handleGoogleCredential(credentialResponse)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Sign-In failed", e)
            showSnackbar("Error: ${e.message ?: "Authentication failed"}")
        }
    }

    private fun handleGoogleCredential(credentialResponse: GetCredentialResponse) {
        try {
            val credential = credentialResponse.credential

            // First try to parse as Google ID token credential.
            if (credential is GoogleIdTokenCredential) {
                handleGoogleIdToken(credential.idToken)
                return
            }

            // Fallback: if the credential is a CustomCredential, try to parse it.
            if (credential is CustomCredential) {
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    handleGoogleIdToken(googleCredential.idToken)
                    return
                }
            }

            // Fallback error handling
            Log.e(TAG, "Unexpected credential type: ${credential::class.simpleName}")
            showSnackbar("Unsupported authentication method")
        } catch (e: Exception) {
            Log.e(TAG, "Error processing credential", e)
            showSnackbar("Authentication failed: ${e.message}")
        }
    }

    private fun handleGoogleIdToken(idToken: String) {
        if (idToken.isBlank()) {
            Log.e(TAG, "Empty Google ID token")
            showSnackbar("Authentication error: Empty token")
            return
        }

        // Proceed with Firebase authentication using the ID token.
        lifecycleScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                firebaseAuth.signInWithCredential(credential)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            showSnackbar("Google Sign-In Successful")
                            firebaseAuth.currentUser?.uid?.let { checkUserProfile(it) }
                        } else {
                            showSnackbar("Google Sign-In Failed")
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Firebase auth failed", e)
                showSnackbar("Authentication failed")
            }
        }
    }

    private fun registerUser(email: String, password: String, selectedRole: String) {
        lifecycleScope.launch {
            try {
                val user = FirebaseAuthManager.registerWithEmail(email, password)
                if (user != null) {
                    showSnackbar("Registration Successful")
                    navigator?.navigateTo(Destination.AccountSetupFragment)
                } else {
                    showSnackbar("Registration Failed")
                }
            } catch (e: Exception) {
                showSnackbar(e.message ?: "An error occurred")
            }
        }
    }

    private fun checkUserProfile(uid: String) {
        val progressBar = ProgressBar(requireContext()).apply {
            id = View.generateViewId() // Optional: helps with debugging constraints
            layoutParams = ConstraintLayout.LayoutParams(
                ConstraintLayout.LayoutParams.WRAP_CONTENT,
                ConstraintLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
            }
        }
        binding.root.addView(progressBar)

        val selectedRole = when (binding.dropdownRegisterRole.text.toString()) {
            "Homemaker" -> "homemaker"
            "Delivery Partner" -> "delivery_partner"
            else -> "tenant"
        }
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {
                SharedPrefManager.putString(SharedPrefManager.KEY_USER_ID, uid)
                SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_ID, dataSnapshot.child("societyId").value.toString())
                SharedPrefManager.putString(SharedPrefManager.KEY_USER_NAME, dataSnapshot.child("name").value.toString())
                SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_NAME, dataSnapshot.child("societyName").value.toString())

                SharedPrefManager.putString(SharedPrefManager.KEY_FLAT_DETAILS,
                    dataSnapshot.child("block").value.toString() +
                            " - ${dataSnapshot.child("apartment_no").value.toString()}"
                )
                SharedPrefManager.putString(SharedPrefManager.KEY_CONTACT_NO, dataSnapshot.child("contact_no").value.toString())
                SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_PROFILE_CREATED, true)
                
                val status = (dataSnapshot.child("status").value as? String) ?: ""
                val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                val role = roleRaw.trim().lowercase()
                
                // Tenant and Owner roles can login without approval, others need "Approved" status
                val canLogin = status.equals("Approved", ignoreCase = true) || 
                               (role == "tenant" || role == "owner") ||
                               (role == "homemaker" || role == "delivery_partner")
                
                if (canLogin) {
                    SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_USER_VERIFIED, true)
                    Log.d(TAG, "checkUserProfile: Verified (role: $role), navigating to appropriate dashboard")
                    binding.root.removeView(progressBar)
                    
                    when (role) {
                        "homemaker" -> navigator?.navigateTo(Destination.HomemakerHomeFragment)
                        "delivery_partner" -> navigator?.navigateTo(Destination.DeliveryPartnerHomeFragment)
                        else -> navigator?.navigateTo(Destination.LocalShops) // Default
                    }
                } else {
                    Log.d(TAG, "checkUserProfile: Not verified, navigating to AccountApprovalFragment")
                    binding.root.removeView(progressBar)
                    navigator?.navigateTo(Destination.AccountApprovalFragment)
                }
            } else {
                // Profile doesn't exist.
                Log.d(TAG, "checkUserProfile: Name does not exist, navigating to AccountSetupFragment")
                binding.root.removeView(progressBar)
                navigator?.navigateTo(Destination.AccountSetupFragment)
            }
        }.addOnFailureListener { exception ->
            Log.e(TAG, "checkUserProfile: Failed to retrieve data", exception)
            binding.root.removeView(progressBar)
            showSnackbar("Error: Unable to verify profile information.")
        }
    }

    private fun showSnackbar(message: String) {
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onDetach() {
        super.onDetach()
        navigator = null
    }

    companion object {
        private const val TAG = "RegisterFragment"
        fun newInstance(): RegisterFragment = RegisterFragment()
    }
}
