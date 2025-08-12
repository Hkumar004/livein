package com.livein.tenant.firebase.storage

import android.net.Uri
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await

object FirebaseStorageManager {

    private val storageReference by lazy { FirebaseStorage.getInstance().reference }

    suspend fun uploadFile(path: String, fileUri: Uri): String {
        val uploadTask = storageReference.child(path).putFile(fileUri).await()
        return uploadTask.storage.downloadUrl.await().toString()
    }
}