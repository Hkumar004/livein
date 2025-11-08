package com.livein.tenant

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.databinding.FragmentLocalShopsBinding
import com.livein.tenant.shops.ui.fragments.ExploreShopsFragment
import com.livein.tenant.shops.ui.fragments.ShopCategoriesFragment

class LocalShopsFragment : Fragment() {

    private lateinit var binding: FragmentLocalShopsBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentLocalShopsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Check user role and load appropriate fragment
        if (savedInstanceState == null) {
            checkUserRoleAndLoadFragment("Local")
        }
    }
    
    private fun checkUserRoleAndLoadFragment(filterType: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            // Not logged in - should not reach here, but if it does, show categories
            loadCategoryFragment(filterType)
            return
        }
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { snapshot ->
            if (!isAdded || activity == null) return@addOnSuccessListener
            
            // Check if user profile exists and is approved
            if (!snapshot.exists() || snapshot.child("name").value == null) {
                // Profile not set up - should not reach here, but handle gracefully
                loadCategoryFragment(filterType)
                return@addOnSuccessListener
            }
            
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            
            // Check if user is approved
            if (!status.equals("Approved", ignoreCase = true)) {
                // User not approved - should not reach here, but handle gracefully
                loadCategoryFragment(filterType)
                return@addOnSuccessListener
            }
            
            val isApprovedShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))
            
            if (isApprovedShopOwner) {
                // Shop owner: Load shop list directly
                loadShopListFragment(filterType)
            } else {
                // Regular user or tenant: Show category grid
                loadCategoryFragment(filterType)
            }
        }.addOnFailureListener {
            if (!isAdded || activity == null) return@addOnFailureListener
            // On error, default to category grid
            loadCategoryFragment(filterType)
        }
    }
    
    private fun loadCategoryFragment(filterType: String) {
        if (!isAdded || activity == null) return
        
        val fragment = ShopCategoriesFragment().apply {
            arguments = Bundle().apply {
                putString("filterType", filterType)
            }
        }
        try {
            childFragmentManager.beginTransaction()
                .replace(R.id.localShopsContainer, fragment)
                .commitAllowingStateLoss()
        } catch (e: IllegalStateException) {
            // Fragment state was lost, ignore
        }
    }
    
    private fun loadShopListFragment(filterType: String) {
        if (!isAdded || activity == null) return
        
        val fragment = ExploreShopsFragment().apply {
            arguments = Bundle().apply {
                putString("filterType", filterType)
                putString("category", "") // Empty category = show all shops
                putBoolean("hide_back_button", true)
                putString("custom_title", "Explore Your Society Shops")
            }
        }
        try {
            childFragmentManager.beginTransaction()
                .replace(R.id.localShopsContainer, fragment)
                .commitAllowingStateLoss()
        } catch (e: IllegalStateException) {
            // Fragment state was lost, ignore
        }
    }
}

