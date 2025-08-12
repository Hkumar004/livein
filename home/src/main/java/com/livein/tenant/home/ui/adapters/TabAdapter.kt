package com.livein.tenant.home.ui.adapters

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.livein.tenant.home.ui.fragments.CollectionsFragment
import com.livein.tenant.home.ui.fragments.ExpensesFragment

class TabAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            0 -> CollectionsFragment()
            1 -> ExpensesFragment()
            else -> throw IllegalArgumentException("Invalid position")
        }
    }
}