package com.livein.tenant.home.ui.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.livein.tenant.home.R

class EditBioDialogFragment : DialogFragment() {

    interface OnSaveListener {
        fun onSave(newBio: String)
    }

    private var currentBio: String = ""
    private var listener: OnSaveListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            currentBio = it.getString(ARG_CURRENT_BIO, "")
        }
        setStyle(STYLE_NORMAL, android.R.style.Theme_Material_Dialog)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.dialog_edit_bio, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val etBio: TextInputEditText = view.findViewById(R.id.etBio)
        val btnCancel: MaterialButton = view.findViewById(R.id.btnCancel)
        val btnSave: MaterialButton = view.findViewById(R.id.btnSave)

        etBio.setText(currentBio)
        etBio.requestFocus()

        btnCancel.setOnClickListener {
            dismiss()
        }

        btnSave.setOnClickListener {
            val newBio = etBio.text?.toString()?.trim() ?: ""
            listener?.onSave(newBio)
            dismiss()
        }
    }

    fun setOnSaveListener(listener: OnSaveListener) {
        this.listener = listener
    }

    companion object {
        private const val ARG_CURRENT_BIO = "currentBio"

        fun newInstance(currentBio: String): EditBioDialogFragment {
            val fragment = EditBioDialogFragment()
            val args = Bundle().apply {
                putString(ARG_CURRENT_BIO, currentBio)
            }
            fragment.arguments = args
            return fragment
        }
    }
}

