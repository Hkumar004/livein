package com.livein.tenant.home.ui.social

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R

class ShareDialogFragment : DialogFragment() {

    private var postId: String? = null

    companion object {
        private const val ARG_POST_ID = "postId"

        fun newInstance(postId: String) = ShareDialogFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_POST_ID, postId)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            postId = it.getString(ARG_POST_ID)
        }
        setStyle(STYLE_NORMAL, com.google.android.material.R.style.ThemeOverlay_Material3_Dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_share, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<MaterialButton>(R.id.btnCopyLink).setOnClickListener {
            copyLinkToClipboard()
        }

        view.findViewById<MaterialButton>(R.id.btnShareExternal).setOnClickListener {
            shareToExternalApps()
        }
    }

    private fun copyLinkToClipboard() {
        val link = generatePostLink()
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Post Link", link)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(requireContext(), "Link copied to clipboard", Toast.LENGTH_SHORT).show()
        dismiss()
    }

    private fun shareToExternalApps() {
        val link = generatePostLink()
        val shareIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, "Check out this post: $link")
            type = "text/plain"
        }
        startActivity(Intent.createChooser(shareIntent, "Share post via"))
        dismiss()
    }

    private fun generatePostLink(): String {
        val societyId = SharedPrefManager.getString("societyId")
        val postId = postId ?: ""
        // Generate deep link - format: livein://post/{societyId}/{postId}
        // Also provide HTTP fallback for better compatibility
        val deepLink = "livein://post/$societyId/$postId"
        val webLink = "https://livein.app/post/$societyId/$postId"
        // Return both links - apps that support deep links will use the first, others can use web
        return "$deepLink\n\nOr open in browser: $webLink"
    }
}

