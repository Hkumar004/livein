package com.livein.tenant.home.data.repository.impl

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.livein.tenant.home.data.model.SocialPost

class SocialRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val pageSize = 10

    fun fetchInitialPosts(
        societyId: String,
        onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore.collection("posts")
            .whereEqualTo("societyId", societyId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(pageSize.toLong())
            .get()
            .addOnSuccessListener { snapshot ->

                val posts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id
                    )
                }

                val lastVisibleDoc = snapshot.documents.lastOrNull()
                onSuccess(posts, lastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }

    fun fetchMorePosts(
        societyId: String,
        lastVisibleDoc: DocumentSnapshot,
        onSuccess: (List<SocialPost>, DocumentSnapshot?) -> Unit,
        onError: (Exception) -> Unit
    ) {
        firestore.collection("posts")
            .whereEqualTo("societyId", societyId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .startAfter(lastVisibleDoc)
            .limit(pageSize.toLong())
            .get()
            .addOnSuccessListener { snapshot ->

                val posts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id
                    )
                }

                val newLastVisibleDoc = snapshot.documents.lastOrNull()
                onSuccess(posts, newLastVisibleDoc)
            }
            .addOnFailureListener { exception ->
                onError(exception)
            }
    }
}
