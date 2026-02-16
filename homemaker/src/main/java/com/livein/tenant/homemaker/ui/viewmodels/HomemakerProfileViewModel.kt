package com.livein.tenant.homemaker.ui.viewmodels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.livein.tenant.core.utils.SharedPrefManager

class HomemakerProfileViewModel : ViewModel() {

    private val _userName = MutableLiveData<String>()
    val userName: LiveData<String> = _userName

    private val _userEmail = MutableLiveData<String>()
    val userEmail: LiveData<String> = _userEmail

    private val _societyName = MutableLiveData<String>()
    val societyName: LiveData<String> = _societyName

    init {
        loadProfileData()
    }

    private fun loadProfileData() {
        // Fetch from SharedPrefManager as the primary source of truth for logged in user details
        _userName.value = SharedPrefManager.getString(SharedPrefManager.KEY_USER_NAME, "N/A")
        _userEmail.value = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email ?: "N/A"
        _societyName.value = SharedPrefManager.getString(SharedPrefManager.KEY_SOCIETY_NAME, "N/A")
    }
}
