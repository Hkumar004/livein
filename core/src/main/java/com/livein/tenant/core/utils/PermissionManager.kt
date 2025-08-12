package com.livein.tenant.core.utils

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

class PermissionManager(private val activity: FragmentActivity) {
    private val cameraPermissionLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Handle permission result, notify caller via a callback or LiveData
    }

    fun requestCameraPermission() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            // Optionally, show your rationale dialog (reusable DialogFragment)
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            // Permission already granted; proceed with camera functionality
        }
    }
}




// How to use

//view.findViewById<View>(R.id.btnCamera).setOnClickListener {
//    if (ContextCompat.checkSelfPermission(
//            requireContext(),
//            Manifest.permission.CAMERA
//        ) != PackageManager.PERMISSION_GRANTED
//    ) {
//        // Show rationale dialog from shared module
//        val rationaleDialog = PermissionRationaleDialog(
//            description = "Camera access is needed to take photos for your polls.",
//            imgPerm = R.drawable.ic_camera, // Example drawable from your shared resources
//            onContinueClick = { dialog ->
//                dialog.dismiss()
//                // Launch the permission request
//                permissionManager.requestCameraPermission()
//            },
//            onCancelClick = { dialog ->
//                dialog.dismiss()
//                // Optionally, show a message or disable functionality
//            }
//        )
//        rationaleDialog.show(childFragmentManager, "PermissionRationale")
//    } else {
//        // Permission already granted; proceed with camera functionality
//        openCamera()
//    }
//}
//}
//
//private fun openCamera() {
//    // Your logic to open the camera goes here
//}
