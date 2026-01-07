package com.livein.tenant.home.ui.social

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.livein.tenant.home.R

class ProfilePhotoBottomSheet : BottomSheetDialogFragment() {

    interface OnOptionSelected {
        fun onTakePhoto()
        fun onChooseFromGallery()
        fun onRemovePhoto()
    }

    private var listener: OnOptionSelected? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.bottom_sheet_profile_photo, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<MaterialButton>(R.id.btnTakePhoto).setOnClickListener {
            listener?.onTakePhoto()
            dismiss()
        }

        view.findViewById<MaterialButton>(R.id.btnChooseFromGallery).setOnClickListener {
            listener?.onChooseFromGallery()
            dismiss()
        }

        view.findViewById<MaterialButton>(R.id.btnRemovePhoto).setOnClickListener {
            listener?.onRemovePhoto()
            dismiss()
        }

        view.findViewById<MaterialButton>(R.id.btnCancel).setOnClickListener {
            dismiss()
        }
    }

    fun setOnOptionSelectedListener(listener: OnOptionSelected) {
        this.listener = listener
    }
}

