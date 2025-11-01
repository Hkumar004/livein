package com.livein.tenant

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.livein.tenant.databinding.FragmentLocalShopsBinding
import com.livein.tenant.shops.ui.fragments.ExploreShopsFragment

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
        
        // Load ExploreShopsFragment with society_shop filter
        if (savedInstanceState == null) {
            val fragment = ExploreShopsFragment().apply {
                arguments = Bundle().apply {
                    putString("shop_type", "society_shop")
                    putBoolean("hide_back_button", true)
                    putString("custom_title", "Explore Your Society Shops")
                }
            }
            childFragmentManager.beginTransaction()
                .replace(R.id.localShopsContainer, fragment)
                .commit()
        }
    }
}

