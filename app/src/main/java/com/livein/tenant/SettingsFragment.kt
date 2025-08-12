package com.livein.tenant

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.livein.tenant.databinding.FragmentSettingsBinding
import com.livein.tenant.core.navigation.AppNavigator
import com.livein.tenant.core.navigation.Destination


class SettingsFragment : Fragment() {

    private lateinit var binding: FragmentSettingsBinding
    private var navigator: AppNavigator? = null


    override fun onAttach(context: Context) {
        super.onAttach(context)
        if (context is AppNavigator) {
            navigator = context
        } else {
            throw IllegalStateException("Host activity must implement Navigator")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        binding = FragmentSettingsBinding.inflate(inflater, container, false)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.apply {

            imgBackSettings.setOnClickListener {
                requireActivity().onBackPressedDispatcher.onBackPressed()
            }


            cardSettings1.setOnClickListener {
                val intent =
                    // For Android 8.0 and above
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, requireActivity().packageName)
                    }
                startActivity(intent)
            }
            cardSettings3.setOnClickListener {
                val packageName = requireActivity().packageName
                val playStoreLink = "https://play.google.com/store/apps/details?id=$packageName"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse(playStoreLink)
                }
                startActivity(intent)
            }
            cardSettings4.setOnClickListener {
                val packageName = requireActivity().packageName // Get your app's package name
                val playStoreLink = "https://play.google.com/store/apps/details?id=$packageName"

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain" // Specify that you're sharing plain text
                    putExtra(Intent.EXTRA_SUBJECT, "Check out Livein app!")
                    putExtra(Intent.EXTRA_TEXT, playStoreLink)
                }

                startActivity(Intent.createChooser(shareIntent, "Share via"))
            }

            cardSettings5.setOnClickListener {
                val url = "https://sites.google.com/view/liveintenant/privacy-policy"
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    data = Uri.parse(url)
                }
                startActivity(intent)
            }

            cardSettings7.setOnClickListener {
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:slotinsolutions@gmail.com?subject=${Uri.encode("Livein Tenant App Feedback")}")
                }
                if (intent.resolveActivity(requireActivity().packageManager) != null) {
                    startActivity(intent)
                } else {
                    Toast.makeText(requireContext(), "No email app found", Toast.LENGTH_SHORT).show()
                }

            }
            cardSettings8.setOnClickListener {
                FirebaseAuth.getInstance().signOut()
                navigator?.navigateTo(Destination.LoginFragment)
            }
        }
    }



    companion object {
        private const val TAG = "SettingsFragment"
        fun newInstance(): SettingsFragment = SettingsFragment()
    }
}