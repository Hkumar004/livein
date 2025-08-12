package com.livein.tenant.firebase.utils


import android.content.Context
import com.google.firebase.FirebaseApp

object FirebaseModule {
    fun initializeFirebase(context: Context) {
        FirebaseApp.initializeApp(context)
//        FirebaseDatabase.getInstance().setPersistenceEnabled(true)
    }
}
