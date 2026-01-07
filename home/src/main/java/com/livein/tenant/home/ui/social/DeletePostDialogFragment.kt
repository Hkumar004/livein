package com.livein.tenant.home.ui.social

import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.livein.tenant.home.R

class DeletePostDialogFragment : DialogFragment() {

    private var onDeleteListener: (() -> Unit)? = null

    companion object {
        fun newInstance(): DeletePostDialogFragment {
            return DeletePostDialogFragment()
        }
    }

    fun setOnDeleteListener(listener: () -> Unit) {
        onDeleteListener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = layoutInflater.inflate(R.layout.dialog_delete_post, null)
        val btnDelete = view.findViewById<MaterialButton>(R.id.btnDelete)
        val btnCancel = view.findViewById<MaterialButton>(R.id.btnCancel)

        btnDelete.setOnClickListener {
            onDeleteListener?.invoke()
            dismiss()
        }

        btnCancel.setOnClickListener {
            dismiss()
        }

        return MaterialAlertDialogBuilder(requireContext())
            .setView(view)
            .create()
    }
}

