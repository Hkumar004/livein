package com.livein.tenant

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.livein.tenant.databinding.FragmentCityShopsBinding
import com.livein.tenant.shops.ui.fragments.ExploreShopsFragment

class CityShopsFragment : Fragment() {

    private lateinit var binding: FragmentCityShopsBinding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentCityShopsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        // Load ExploreShopsFragment with city_shop filter
        if (savedInstanceState == null) {
            val fragment = ExploreShopsFragment().apply {
                arguments = Bundle().apply {
                    putString("shop_type", "city_shop")
                    putBoolean("hide_back_button", true)
                    putString("custom_title", "Explore City Shops")
                }
            }
            childFragmentManager.beginTransaction()
                .replace(R.id.cityShopsContainer, fragment)
                .commit()
        }
    }
}
