package com.livein.tenant.home.ui.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.livein.tenant.home.R

class EditNameDialogFragment : DialogFragment() {

    interface OnSaveListener {
        fun onSave(newName: String)
    }

    private var currentName: String = ""
    private var listener: OnSaveListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            currentName = it.getString(ARG_CURRENT_NAME, "")
        }
        setStyle(STYLE_NORMAL, android.R.style.Theme_Material_Dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_edit_name, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val etName: TextInputEditText = view.findViewById(R.id.etName)
        val btnCancel: MaterialButton = view.findViewById(R.id.btnCancel)
        val btnSave: MaterialButton = view.findViewById(R.id.btnSave)

        etName.setText(currentName)
        etName.requestFocus()

        btnCancel.setOnClickListener {
            dismiss()
        }

        btnSave.setOnClickListener {
            val newName = etName.text?.toString()?.trim() ?: ""
            if (newName.isNotEmpty()) {
                listener?.onSave(newName)
                dismiss()
            }
        }
    }

    fun setOnSaveListener(listener: OnSaveListener) {
        this.listener = listener
    }

    companion object {
        private const val ARG_CURRENT_NAME = "currentName"

        fun newInstance(currentName: String): EditNameDialogFragment {
            val fragment = EditNameDialogFragment()
            val args = Bundle().apply {
                putString(ARG_CURRENT_NAME, currentName)
            }
            fragment.arguments = args
            return fragment
        }
    }
}

