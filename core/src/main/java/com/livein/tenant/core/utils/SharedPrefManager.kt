package com.livein.tenant.core.utils

import android.content.Context
import android.content.SharedPreferences

object SharedPrefManager {
    private const val PREF_NAME = "app_preferences"
    
    // Keys
    const val KEY_USER_ID = "userId"
    const val KEY_SOCIETY_ID = "societyId"
    const val KEY_ROLE = "role"
    const val KEY_USER_NAME = "userName"
    const val KEY_SOCIETY_NAME = "societyName"
    const val KEY_FLAT_DETAILS = "flatDetails"
    const val KEY_CONTACT_NO = "contactNo"
    const val KEY_IS_PROFILE_CREATED = "isProfileCreated"
    const val KEY_IS_USER_VERIFIED = "isUserVerified"

    private lateinit var sharedPreferences: SharedPreferences

    fun initialize(context: Context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun putString(key: String, value: String) {
        sharedPreferences.edit().putString(key, value).apply()
    }

    fun getString(key: String, defaultValue: String = ""): String {
        return sharedPreferences.getString(key, defaultValue) ?: defaultValue
    }

    fun putBoolean(key: String, value: Boolean) {
        sharedPreferences.edit().putBoolean(key, value).apply()
    }

    fun getBoolean(key: String, defaultValue: Boolean = false): Boolean {
        return sharedPreferences.getBoolean(key, defaultValue)
    }

    fun putInt(key: String, value: Int) {
        sharedPreferences.edit().putInt(key, value).apply()
    }

    fun getInt(key: String, defaultValue: Int = 0): Int {
        return sharedPreferences.getInt(key, defaultValue)
    }

    fun isProfileCreated(): Boolean = getBoolean(KEY_IS_PROFILE_CREATED)
    fun isUserVerified(): Boolean = getBoolean(KEY_IS_USER_VERIFIED)

    fun remove(key: String) {
        sharedPreferences.edit().remove(key).apply()
    }

    fun clear() {
        sharedPreferences.edit().clear().apply()
    }
}