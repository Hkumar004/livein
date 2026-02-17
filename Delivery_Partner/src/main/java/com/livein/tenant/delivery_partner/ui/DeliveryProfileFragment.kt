package com.livein.tenant.delivery_partner.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.delivery_partner.databinding.FragmentDeliveryProfileBinding

class DeliveryProfileFragment : Fragment() {

    private var _binding: FragmentDeliveryProfileBinding? = null
    private val binding
        get() = _binding!!

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeliveryProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        displayProfile()
        setupListeners()
    }

    private fun displayProfile() {
        val name = SharedPrefManager.getString(SharedPrefManager.KEY_USER_NAME)
        val email = FirebaseAuth.getInstance().currentUser?.email ?: ""
        val phone = SharedPrefManager.getString(SharedPrefManager.KEY_CONTACT_NO)

        binding.tvProfileName.text = name.ifEmpty { "Delivery Partner" }
        binding.tvProfileEmail.text = email.ifEmpty { "Not set" }
        binding.tvProfilePhone.text = phone.ifEmpty { "Not set" }
    }

    private fun setupListeners() {
        binding.btnLogoutProfile.setOnClickListener { logout() }
    }

    private fun logout() {
        (activity as? com.livein.tenant.delivery_partner.DeliveryPartnerActivity)?.let {
            val intent =
                    Intent(
                            requireContext(),
                            Class.forName("com.livein.tenant.ui.main.MainActivity")
                    )
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            SharedPrefManager.clear()
            FirebaseAuth.getInstance().signOut()
            startActivity(intent)
            activity?.finish()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
