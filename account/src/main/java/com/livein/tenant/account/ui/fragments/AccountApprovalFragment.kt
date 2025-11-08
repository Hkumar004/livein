package com.livein.tenant.account.ui.fragments

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.account.R
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination

class AccountApprovalFragment : Fragment() {

    private var navigator: AppNavigator? = null
    private lateinit var sharedPref: SharedPreferences
    private var isUserVerified: Boolean = false
    private var userStatusListener: ValueEventListener? = null
    private var currentUserUid: String? = null
    private var userRef: DatabaseReference? = null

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
        // Initialize Navigator here if necessary
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_account_approval, container, false)

        currentUserUid = FirebaseAuth.getInstance().currentUser?.uid
        sharedPref = this.requireActivity().getSharedPreferences("pref", Context.MODE_PRIVATE)
        
        if (currentUserUid != null) {
            setupRealTimeListeners()
        } else {
            Toast.makeText(requireContext(), "Login Expired, Please login again", Toast.LENGTH_SHORT).show()
            navigator?.navigateTo(Destination.LoginFragment)
        }

        return view
    }

    private fun setupRealTimeListeners() {
        val database: DatabaseReference = FirebaseDatabase.getInstance().reference
        val uid = currentUserUid ?: return
        
        userRef = database.child("users").child(uid)
        
        // Listen for user status changes in real-time
        userStatusListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Check if fragment is still attached before processing
                if (!isAdded || activity == null) {
                    Log.d(TAG, "Fragment not attached, skipping status check")
                    return
                }
                
                val roleRaw = (snapshot.child("role").value as? String) ?: ""
                val statusRaw = (snapshot.child("status").value as? String) ?: ""
                val role = roleRaw.trim().lowercase()
                val status = statusRaw.trim()
                
                Log.d(TAG, "User status changed - Role: $role, Status: $status")
                
                // Check if user is approved
                if (status.equals("Approved", ignoreCase = true)) {
                    // User account is approved - navigate to home
                    // Shop status doesn't block app access, it only affects shop functionality
                    Log.d(TAG, "User is approved, navigating to Society Shops")
                    navigateToHome()
                } else {
                    // User not approved yet - keep showing pending screen
                    Log.d(TAG, "User status is not approved: $status - staying on approval screen")
                }
            }
            
            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Error listening to user status: ${error.message}")
            }
        }
        
        userRef?.addValueEventListener(userStatusListener!!)
    }
    
    private fun navigateToHome() {
        val editor = sharedPref.edit()
        editor.putBoolean("isUserVerified", true)
        editor.apply()
        
        // Remove listeners before navigating
        cleanupListeners()
        
        // Navigate to Society Shops (Local Shops) by default
        navigator?.navigateTo(Destination.LocalShops)
    }
    
    private fun cleanupListeners() {
        userStatusListener?.let {
            userRef?.removeEventListener(it)
        }
        userStatusListener = null
    }

    override fun onDestroyView() {
        super.onDestroyView()
        cleanupListeners()
    }

    companion object {
        private const val TAG = "AccountApprovalFragment"
        fun newInstance(): AccountApprovalFragment = AccountApprovalFragment()
    }
}
