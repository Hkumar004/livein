package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.homemaker.databinding.FragmentHomemakerProfileBinding
import com.livein.tenant.homemaker.ui.viewmodels.HomemakerProfileViewModel

class HomemakerProfileFragment : Fragment() {

    private var _binding: FragmentHomemakerProfileBinding? = null
    private val binding
        get() = _binding!!

    private val viewModel: HomemakerProfileViewModel by viewModels()

    override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomemakerProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupObservers()
        
        binding.btnLogout.setOnClickListener {
            (activity as? com.livein.tenant.homemaker.HomemakerActivity)?.let { homemakerActivity ->
                // Reflectively call or cast to call logout
                // Since HomemakerActivity is in the same module, we can just cast
                val intent = android.content.Intent(
                    requireContext(),
                    Class.forName("com.livein.tenant.ui.main.MainActivity")
                )
                intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                SharedPrefManager.clear()
                com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
                startActivity(intent)
                requireActivity().finish()
            }
        }
    }

    private fun setupObservers() {
        viewModel.userName.observe(viewLifecycleOwner) { name ->
            binding.tvProfileName.text = name
        }

        viewModel.userEmail.observe(viewLifecycleOwner) { email ->
            binding.tvProfileEmail.text = email
        }

        viewModel.societyName.observe(viewLifecycleOwner) { society ->
            binding.tvProfileSociety.text = society
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
