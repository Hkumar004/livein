package com.livein.tenant.home.ui.dialogs

import android.app.Dialog
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.snackbar.Snackbar
import com.livein.tenant.home.data.model.ChildInfo
import com.livein.tenant.home.data.model.ParentInfo
import com.livein.tenant.home.databinding.BottomSheetChildDetailsBinding
import com.livein.tenant.core.utils.SharedPrefManager

class ChildDetailsBottomSheet(
    private val onDetailsSubmitted: (ChildInfo, ParentInfo) -> Unit
) : BottomSheetDialogFragment() {

    private var _binding: BottomSheetChildDetailsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        Log.d(TAG, "onCreateView: Creating child details bottom sheet")
        _binding = BottomSheetChildDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState) as BottomSheetDialog
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
            if (bottomSheet != null) {
                val behavior = BottomSheetBehavior.from(bottomSheet)
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
        }
        return dialog
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Pre-fill parent info from SharedPrefs
        val savedParentName = SharedPrefManager.getString("userName")
        val savedParentPhone = SharedPrefManager.getString("contactNo")

        Log.d(TAG, "onViewCreated: Pre-filling parent info - name=$savedParentName, phone=$savedParentPhone")
        binding.etParentName.setText(savedParentName)
        binding.etParentPhone.setText(savedParentPhone)

        binding.btnProceed.setOnClickListener {
            val childName = binding.etChildName.text?.toString()?.trim() ?: ""
            val childAge = binding.etChildAge.text?.toString()?.trim() ?: ""
            val schoolTiming = binding.etSchoolTiming.text?.toString()?.trim() ?: ""
            val address = binding.etAddress.text?.toString()?.trim() ?: ""
            val parentName = binding.etParentName.text?.toString()?.trim() ?: ""
            val phoneNumber = binding.etParentPhone.text?.toString()?.trim() ?: ""

            if (childName.isEmpty() || childAge.isEmpty() || schoolTiming.isEmpty() ||
                address.isEmpty() || parentName.isEmpty() || phoneNumber.isEmpty()
            ) {
                Log.w(TAG, "btnProceed: Validation failed - missing fields")
                Snackbar.make(binding.root, "Please fill all fields", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            Log.d(TAG, "btnProceed: Validation passed - child=$childName, parent=$parentName")

            val childInfo = ChildInfo(
                name = childName,
                age = childAge,
                schoolTiming = schoolTiming,
                address = address
            )

            val parentInfo = ParentInfo(
                parentName = parentName,
                phoneNumber = phoneNumber
            )

            onDetailsSubmitted(childInfo, parentInfo)
            Log.d(TAG, "btnProceed: Details submitted successfully")
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        Log.d(TAG, "onDestroyView: Cleaning up")
        _binding = null
    }

    companion object {
        const val TAG = "ChildDetailsBottomSheet"
    }
}
