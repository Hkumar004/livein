package com.livein.tenant.onboarding.ui.fragments

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.Toast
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
import com.livein.tenant.firebase.messaging.FCMTokenManager
import com.livein.tenant.firebase.utils.FirebaseModule
import com.livein.tenant.onboarding.databinding.FragmentLoginBinding
import kotlinx.coroutines.launch

class LoginFragment : Fragment() {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private var navigator: AppNavigator? = null

    private lateinit var credentialManager: CredentialManager
    private lateinit var firebaseAuth: FirebaseAuth
    private var isProfileCreated: Boolean = false
    private var isUserVerified: Boolean = false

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
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Check if Firebase is initialized
        if (!FirebaseModule.isFirebaseInitialized()) {
            Log.w(TAG, "Firebase not initialized. Login features will be disabled.")
            showSnackbar("Firebase not configured. Please add google-services.json to enable login.")
            setupListeners() // Still setup listeners, but they won't work
            return
        }

        try {
            firebaseAuth = FirebaseAuth.getInstance()
            isProfileCreated = SharedPrefManager.isProfileCreated()
            isUserVerified = SharedPrefManager.isUserVerified()
            credentialManager = CredentialManager.create(requireContext())

            // Check if user is already signed in
            val currentUser = firebaseAuth.currentUser
            currentUser?.let {
                handleExistingUser()
                return
            }

            setupListeners()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Firebase not available", e)
            showSnackbar("Firebase authentication not available. Please configure google-services.json")
        }
    }

    private fun handleExistingUser() {
        if (isProfileCreated) {
            val societyId = SharedPrefManager.getString(SharedPrefManager.KEY_SOCIETY_ID)
            
            // If societyId is missing, re-fetch profile data instead of navigating
            if (societyId.isEmpty()) {
                val currentUser = firebaseAuth.currentUser
                if (currentUser != null) {
                    checkUserProfile(currentUser.uid)
                    return
                }
            }

            if (isUserVerified) {
                val role = SharedPrefManager.getString(SharedPrefManager.KEY_ROLE).lowercase()
                when (role) {
                    "homemaker" -> navigator?.navigateTo(Destination.HomemakerHomeFragment)
                    "delivery_partner" -> navigator?.navigateTo(Destination.DeliveryPartnerHomeFragment)
                    else -> navigator?.navigateTo(Destination.LocalShops)
                }
            } else {
                navigator?.navigateTo(Destination.AccountApprovalFragment)
            }
        } else {
            navigator?.navigateTo(Destination.AccountSetupFragment)
        }
    }

    private fun setupListeners() {
        binding.buttonSendOtp.setOnClickListener {
            val email = binding.textMailLogin.text.toString().trim()
            val password = binding.textPassLogin.text.toString().trim()

            if (validateFields(email, password)) {
                loginUser(email, password)
            }
        }

        binding.btnSigninGoogle.setOnClickListener {
            lifecycleScope.launch {
                signInWithGoogle()
            }
        }

        binding.textForgotPass.setOnClickListener {
            val email = binding.textMailLogin.text.toString().trim()
            if (email.isNotEmpty()) {
                resetPassword(email)
            } else {
                showSnackbar("Enter your email to reset password")
            }
        }

        binding.textRegisterpageRedirect.setOnClickListener {
            navigator?.navigateTo(Destination.RegisterFragment())
        }
    }

    private suspend fun signInWithGoogle() {
        try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId("626948946882-n4a0obur57v8e0slovtusuve1uqiuntd.apps.googleusercontent.com")
                .setFilterByAuthorizedAccounts(false)  // Allow new users
                .setAutoSelectEnabled(true)            // Enable one-tap
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val credentialResponse = credentialManager.getCredential(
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

            // First try to parse as Google ID token
            if (credential is GoogleIdTokenCredential) {
                handleGoogleIdToken(credential.idToken)
                return
            }

            // If not direct Google credential, try parsing from CustomCredential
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

        // Proceed with Firebase authentication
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

    private fun checkUserProfile(uid: String) {
        if (!FirebaseModule.isFirebaseInitialized()) {
            showSnackbar("Firebase not available")
            return
        }

        val progressBar = ProgressBar(requireContext()).apply {
            id = View.generateViewId()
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

        try {
            val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { dataSnapshot ->
            if (dataSnapshot.exists() && dataSnapshot.child("name").value != null) {
                // Save user ID for FCM token management
                SharedPrefManager.putString(SharedPrefManager.KEY_USER_ID, uid)
                SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_ID, dataSnapshot.child("societyId").value.toString())
                SharedPrefManager.putString(SharedPrefManager.KEY_USER_NAME, dataSnapshot.child("name").value.toString())
                SharedPrefManager.putString(SharedPrefManager.KEY_SOCIETY_NAME, dataSnapshot.child("societyName").value.toString())

                SharedPrefManager.putString(
                    SharedPrefManager.KEY_FLAT_DETAILS,
                    dataSnapshot.child("block").value.toString() + " - ${dataSnapshot.child("apartment_no").value.toString()}"
                )
                SharedPrefManager.putString(SharedPrefManager.KEY_CONTACT_NO, dataSnapshot.child("contact_no").value.toString())
                SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_PROFILE_CREATED, true)

                val status = (dataSnapshot.child("status").value as? String) ?: ""
                val roleRaw = (dataSnapshot.child("role").value as? String) ?: ""
                val role = roleRaw.trim().lowercase()
                SharedPrefManager.putString(SharedPrefManager.KEY_ROLE, role)

                // Tenant, Owner, Homemaker, and Delivery Partner roles can login without manual approval
                val canLogin = status.equals("Approved", ignoreCase = true) || 
                               (role == "tenant" || role == "owner" || role == "homemaker" || role == "delivery_partner")
                
                if (canLogin) {
                    SharedPrefManager.putBoolean(SharedPrefManager.KEY_IS_USER_VERIFIED, true)

                    val savedSocietyId = SharedPrefManager.getString(SharedPrefManager.KEY_SOCIETY_ID)
                    if (savedSocietyId.isNotEmpty() && uid.isNotEmpty()) {
                        lifecycleScope.launch {
                            try {
                                // Subscribe to society topic
                                FCMTokenManager.subscribeToSocietyTopic(savedSocietyId)
                                
                                // Generate and save FCM token
                                val token = FCMTokenManager.generateAndSaveToken(savedSocietyId, uid)
                                if (token != null) {
                                    Log.d("LoginFragment", "✅ FCM token registered successfully for user: $uid")
                                } else {
                                    Log.e("LoginFragment", "❌ Failed to register FCM token for user: $uid")
                                }
                            } catch (e: Exception) {
                                Log.e("LoginFragment", "❌ Error registering FCM token", e)
                            }
                        }
                    } else {
                        Log.w("LoginFragment", "⚠️ Cannot register FCM token: societyId or userId is empty")
                    }
                    
                    (binding.root as ViewGroup).removeView(progressBar)
                    when (role) {
                        "homemaker" -> navigator?.navigateTo(Destination.HomemakerHomeFragment)
                        "delivery_partner" -> navigator?.navigateTo(Destination.DeliveryPartnerHomeFragment)
                        else -> navigator?.navigateTo(Destination.LocalShops)
                    }
                } else {
                    (binding.root as ViewGroup).removeView(progressBar)
                    navigator?.navigateTo(Destination.AccountApprovalFragment)
                }
            } else {
                (binding.root as ViewGroup).removeView(progressBar)
                navigator?.navigateTo(Destination.AccountSetupFragment)
            }
        }.addOnFailureListener { exception ->
            (binding.root as ViewGroup).removeView(progressBar)
            // Use Toast instead of Snackbar to avoid FragmentContainerView issue
            Toast.makeText(requireContext(), "Error: Unable to verify profile information.", Toast.LENGTH_SHORT).show()
        }
        } catch (e: IllegalStateException) {
            (binding.root as ViewGroup).removeView(progressBar)
            Log.e(TAG, "Firebase Database not available", e)
            // Use Toast instead of Snackbar to avoid FragmentContainerView issue
            Toast.makeText(requireContext(), "Firebase not configured. Please add google-services.json", Toast.LENGTH_SHORT).show()
        }
    }

    private fun validateFields(email: String, password: String): Boolean {
        var isValid = true

        if (email.isEmpty()) {
            binding.textEmailInputLayout.error = "Email cannot be empty"
            isValid = false
        } else {
            binding.textEmailInputLayout.error = null
        }

        if (password.isEmpty()) {
            binding.textInputLayout.error = "Password cannot be empty"
            isValid = false
        } else {
            binding.textInputLayout.error = null
        }

        return isValid
    }

    private fun loginUser(email: String, password: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val user = FirebaseAuthManager.loginWithEmail(email, password)
                if (user != null) {
                    // Use Toast instead of Snackbar to avoid FragmentContainerView issue
                    Toast.makeText(requireContext(), "Login Successful", Toast.LENGTH_SHORT).show()
                    val currentUserUid = firebaseAuth.currentUser?.uid
                    if (currentUserUid != null) {
                        checkUserProfile(currentUserUid)
                    }
                } else {
                    // Use Toast instead of Snackbar to avoid FragmentContainerView issue
                    Toast.makeText(requireContext(), "Login Failed", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                // Use Toast instead of Snackbar to avoid FragmentContainerView issue
                Toast.makeText(requireContext(), e.message ?: "An error occurred", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resetPassword(email: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                FirebaseAuthManager.sendPasswordResetEmail(email)
                // Use Toast instead of Snackbar to avoid FragmentContainerView issue
                Toast.makeText(requireContext(), "Password reset email sent", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                // Use Toast instead of Snackbar to avoid FragmentContainerView issue
                Toast.makeText(requireContext(), e.message ?: "Failed to send reset email", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showSnackbar(message: String) {
        // Use Toast instead of Snackbar to avoid FragmentContainerView issue
        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val TAG = "LoginFragment"
    }
}