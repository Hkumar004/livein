package com.livein.tenant.account.ui.fragments

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.account.R
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination

class AccountApprovalFragment : Fragment() {

    private var navigator: AppNavigator? = null
    private lateinit var sharedPref: SharedPreferences
    private var isUserVerified: Boolean = false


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

        val currentUserUid = FirebaseAuth.getInstance().currentUser?.uid

        sharedPref = this.requireActivity().getSharedPreferences("pref", Context.MODE_PRIVATE)
        // Reference to the Firebase Realtime Database
        val database: DatabaseReference = FirebaseDatabase.getInstance().reference
        if (currentUserUid != null){
            val userRef = database.child("users").child(currentUserUid)
            // Fetch user data
            userRef.get().addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Get the status value from the data
                    val status = task.result?.child("status")?.getValue(String::class.java)

                    // Check if the status is "Approved"
                    if (status == "Approved") {
                        val editor = sharedPref.edit()
                        editor.putBoolean("isUserVerified", true)
                        editor.apply()
                        // If approved, navigate to the HomeFragment
                        navigator?.navigateTo(Destination.HomeFragment)
                    } else {
                        // If not approved, do nothing or handle accordingly
                        // You can also show a message or redirect to another page
                    }
                } else {
                    // Handle any errors that occur during data retrieval
                }
            }
        }else {
            Toast.makeText(requireContext(), "Login Expired, Please login again", Toast.LENGTH_SHORT).show()
            navigator?.navigateTo(Destination.LoginFragment)
        }



        return view
    }

    companion object {
        private const val TAG = "AccountApprovalFragment"
        fun newInstance(): AccountApprovalFragment = AccountApprovalFragment()
    }
}
