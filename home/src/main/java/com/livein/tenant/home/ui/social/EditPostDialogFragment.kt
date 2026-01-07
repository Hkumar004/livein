package com.livein.tenant.home.ui.social

import android.app.Dialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.livein.tenant.home.R

class EditPostDialogFragment : DialogFragment() {

    private var postId: String? = null
    private var currentCaption: String? = null
    private var onSaveListener: ((String) -> Unit)? = null

    companion object {
        private const val ARG_POST_ID = "postId"
        private const val ARG_CAPTION = "caption"

        fun newInstance(postId: String, caption: String): EditPostDialogFragment {
            return EditPostDialogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_POST_ID, postId)
                    putString(ARG_CAPTION, caption)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            postId = it.getString(ARG_POST_ID)
            currentCaption = it.getString(ARG_CAPTION, "")
        }
    }

    fun setOnSaveListener(listener: (String) -> Unit) {
        onSaveListener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = layoutInflater.inflate(R.layout.dialog_edit_post, null)
        val etCaption = view.findViewById<TextInputEditText>(R.id.etCaption)
        val btnSave = view.findViewById<MaterialButton>(R.id.btnSave)
        val btnCancel = view.findViewById<MaterialButton>(R.id.btnCancel)

        etCaption.setText(currentCaption)

        // Enable/disable save button based on text changes
        etCaption.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString()?.trim() ?: ""
                btnSave.isEnabled = text.isNotEmpty() && text != currentCaption
            }
        })

        btnSave.isEnabled = false

        btnSave.setOnClickListener {
            val newCaption = etCaption.text?.toString()?.trim() ?: ""
            if (newCaption.isEmpty()) {
                Toast.makeText(requireContext(), "Caption cannot be empty", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newCaption.length > 500) {
                Toast.makeText(requireContext(), "Caption cannot exceed 500 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            onSaveListener?.invoke(newCaption)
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

