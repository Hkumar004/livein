package com.livein.tenant.homemaker.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.livein.tenant.homemaker.databinding.FragmentHomemakerProfileBinding

class HomemakerProfileFragment : Fragment() {

    private var _binding: FragmentHomemakerProfileBinding? = null
    private val binding
        get() = _binding!!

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
        binding.btnLogout.setOnClickListener {
            com.google.firebase.auth.FirebaseAuth.getInstance().signOut()
            try {
                // Navigate back to MainActivity (Login flow)
                val intent =
                        android.content.Intent(
                                requireContext(),
                                Class.forName("com.livein.tenant.ui.main.MainActivity")
                        )
                intent.flags =
                        android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
            } catch (e: ClassNotFoundException) {
                e.printStackTrace()
                // Fallback: just finish affinity
                requireActivity().finishAffinity()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
