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
            // Not logged in - show categories
            loadCategoryFragment(filterType)
            return
        }
        
        val databaseRef = FirebaseDatabase.getInstance().getReference("users").child(uid)
        databaseRef.get().addOnSuccessListener { snapshot ->
            val roleRaw = (snapshot.child("role").value as? String) ?: ""
            val statusRaw = (snapshot.child("status").value as? String) ?: ""
            val role = roleRaw.trim().lowercase()
            val status = statusRaw.trim()
            
            val isApprovedShopOwner = (role == "shop_owner" && status.equals("Approved", ignoreCase = true))
            
            if (isApprovedShopOwner) {
                // Shop owner: Load shop list directly
                loadShopListFragment(filterType)
            } else {
                // Regular user or tenant: Show category grid
                loadCategoryFragment(filterType)
            }
        }.addOnFailureListener {
            // On error, default to category grid
            loadCategoryFragment(filterType)
        }
    }
    
    private fun loadCategoryFragment(filterType: String) {
        val fragment = ShopCategoriesFragment().apply {
            arguments = Bundle().apply {
                putString("filterType", filterType)
            }
        }
        childFragmentManager.beginTransaction()
            .replace(R.id.localShopsContainer, fragment)
            .commit()
    }
    
    private fun loadShopListFragment(filterType: String) {
        val fragment = ExploreShopsFragment().apply {
            arguments = Bundle().apply {
                putString("filterType", filterType)
                putString("category", "") // Empty category = show all shops
                putBoolean("hide_back_button", true)
                putString("custom_title", "Explore Your Society Shops")
            }
        }
        childFragmentManager.beginTransaction()
            .replace(R.id.localShopsContainer, fragment)
            .commit()
    }
}

