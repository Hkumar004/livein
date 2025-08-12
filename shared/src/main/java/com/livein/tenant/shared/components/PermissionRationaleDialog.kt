package com.livein.tenant.shared.components

import android.app.Dialog
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.bumptech.glide.Glide
import com.livein.tenant.shared.R

class PermissionRationaleDialog(
    private val description: String,
    private val imgPerm: Int,
    private val onContinueClick: (AlertDialog) -> Unit,
    private val onCancelClick: (AlertDialog) -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialogView = requireActivity().layoutInflater.inflate(R.layout.dialog_permissions, null)
        val textContinue = dialogView.findViewById<TextView>(R.id.text_perm_continue)
        val textNotNow = dialogView.findViewById<TextView>(R.id.text_perm_dismiss)
        val textDescription = dialogView.findViewById<TextView>(R.id.text_permission_description)
        val imgPermission = dialogView.findViewById<ImageView>(R.id.img_permission)

        // Load the image using Glide or any image loading library
        Glide.with(requireContext())
            .load(imgPerm)
            .placeholder(R.drawable.livein_circle_icon)
            .into(imgPermission)

        textDescription.text = description

        val builder = AlertDialog.Builder(requireContext()).setView(dialogView)
        val dialog = builder.create()

        textContinue.setOnClickListener {
            onContinueClick(dialog)
        }

        textNotNow.setOnClickListener {
            onCancelClick(dialog)
        }

        // Optional: customize the dialog window
        dialog.window?.apply {
            setBackgroundDrawableResource(R.drawable.dialog_curveshape)
            setLayout((resources.displayMetrics.widthPixels * 0.85).toInt(), WindowManager.LayoutParams.WRAP_CONTENT)
            setGravity(Gravity.CENTER)
        }

        return dialog
    }
}
