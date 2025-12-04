package com.livein.tenant.firebase.chef

import android.util.Log
import com.google.firebase.database.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CompletableDeferred

/**
 * Repository for managing ChefRequests in Firebase Realtime Database
 */
class ChefRequestRepository(
    private val db: DatabaseReference = FirebaseDatabase.getInstance().reference
) {
    private val collectionRef = db.child("ChefRequests")
    private val TAG = "ChefRequestRepository"

    /**
     * Create a new chef request
     */
    suspend fun createRequest(request: ChefRequest): String {
        val requestRef = collectionRef.push()
        val requestId = requestRef.key ?: throw IllegalStateException("Failed to generate request ID")
        val toSave = request.copy(requestId = requestId).apply {
            updateCompositeKeys()
        }
        
        requestRef.setValue(toSave).await()
        Log.d(TAG, "✅ Created request: $requestId")
        
        // Notify all chefs in the society about the new request
        CoroutineScope(Dispatchers.IO).launch {
            ChefNotificationHelper.notifyChefsNewRequest(
                societyId = request.societyId,
                tenantName = request.tenantName,
                foodDescription = request.foodDescription
            )
        }
        
        return requestId
    }

    /**
     * Listen for all tenant's requests (history)
     * Returns all requests sorted by createdAt (newest first)
     */
    fun listenTenantAllRequests(
        tenantId: String,
        onList: (List<ChefRequest>) -> Unit,
        onError: (Exception) -> Unit
    ): ValueEventListener {
        val query = collectionRef
            .orderByChild("tenantId")
            .equalTo(tenantId)
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val list = mutableListOf<ChefRequest>()
                    snapshot.children.forEach { child ->
                        val request = child.getValue(ChefRequest::class.java)
                        if (request != null) {
                            list.add(request.copy(requestId = child.key ?: ""))
                        }
                    }
                    // Sort by createdAt descending (newest first)
                    list.sortByDescending { it.createdAt }
                    onList(list)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing request history", e)
                    onError(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Listener cancelled: ${error.message}")
                onError(error.toException())
            }
        }
        
        query.addValueEventListener(listener)
        return listener
    }

    /**
     * Listen for tenant's active request (PENDING or ACCEPTED)
     * Returns the most recent active request
     */
    fun listenTenantActiveRequest(
        tenantId: String,
        onChange: (ChefRequest?) -> Unit,
        onError: (Exception) -> Unit
    ): ValueEventListener {
        val query = collectionRef
            .orderByChild("tenantId")
            .equalTo(tenantId)
            .limitToLast(1) // Get most recent
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    var activeRequest: ChefRequest? = null
                    snapshot.children.forEach { child ->
                        val request = child.getValue(ChefRequest::class.java)
                        if (request != null) {
                            // Check if status is PENDING or ACCEPTED
                            if (request.status == "PENDING" || request.status == "ACCEPTED") {
                                // Get the most recent one (by createdAt)
                                val currentActive = activeRequest
                                if (currentActive == null || request.createdAt > currentActive.createdAt) {
                                    activeRequest = request.copy(requestId = child.key ?: "")
                                }
                            }
                        }
                    }
                    onChange(activeRequest)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing request data", e)
                    onError(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Listener cancelled: ${error.message}")
                onError(error.toException())
            }
        }
        
        query.addValueEventListener(listener)
        return listener
    }

    /**
     * Listen for pending requests in a society
     */
    fun listenPendingForSociety(
        societyId: String,
        onList: (List<ChefRequest>) -> Unit,
        onError: (Exception) -> Unit
    ): ValueEventListener {
        val query = collectionRef
            .orderByChild("societyId_status")
            .equalTo("${societyId}_PENDING")
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val list = mutableListOf<ChefRequest>()
                    snapshot.children.forEach { child ->
                        val request = child.getValue(ChefRequest::class.java)
                        if (request != null && request.status == "PENDING" && request.societyId == societyId) {
                            list.add(request.copy(requestId = child.key ?: ""))
                        }
                    }
                    // Sort by createdAt ascending
                    list.sortBy { it.createdAt }
                    onList(list)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing pending requests", e)
                    onError(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Listener cancelled: ${error.message}")
                onError(error.toException())
            }
        }
        
        query.addValueEventListener(listener)
        return listener
    }

    /**
     * Listen for active orders accepted by a chef
     */
    fun listenActiveForChef(
        chefId: String,
        onList: (List<ChefRequest>) -> Unit,
        onError: (Exception) -> Unit
    ): ValueEventListener {
        val query = collectionRef
            .orderByChild("acceptedByChefId_status")
            .equalTo("${chefId}_ACCEPTED")
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val list = mutableListOf<ChefRequest>()
                    snapshot.children.forEach { child ->
                        val request = child.getValue(ChefRequest::class.java)
                        if (request != null && 
                            request.status == "ACCEPTED" && 
                            request.acceptedByChefId == chefId) {
                            list.add(request.copy(requestId = child.key ?: ""))
                        }
                    }
                    // Sort by createdAt ascending
                    list.sortBy { it.createdAt }
                    onList(list)
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing active orders", e)
                    onError(e)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e(TAG, "Listener cancelled: ${error.message}")
                onError(error.toException())
            }
        }
        
        query.addValueEventListener(listener)
        return listener
    }

    /**
     * Accept a request using Realtime Database transaction
     * Prevents race conditions when multiple chefs try to accept the same request
     */
    suspend fun acceptRequestWithTransaction(
        requestId: String,
        chefId: String,
        chefName: String,
        chefPhone: String
    ) {
        val requestRef = collectionRef.child(requestId)
        
        // First get the request to extract notification data
        val snapshot = requestRef.get().await()
        val originalRequest = snapshot.getValue(ChefRequest::class.java)
        
        if (originalRequest == null) {
            throw IllegalStateException("Request no longer exists")
        }
        
        val tenantId = originalRequest.tenantId
        val societyId = originalRequest.societyId
        val foodDescription = originalRequest.foodDescription
        
        // Run transaction to atomically accept the request
        val deferred = CompletableDeferred<Boolean>()
        
        try {
            requestRef.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val request = currentData.getValue(ChefRequest::class.java)
                    
                    if (request == null) {
                        return Transaction.abort()
                    }
                    
                    if (request.status != "PENDING") {
                        return Transaction.abort()
                    }
                    
                    // Update the request
                    request.status = "ACCEPTED"
                    request.acceptedByChefId = chefId
                    request.acceptedByChefName = chefName
                    request.acceptedByChefPhone = chefPhone
                    request.updateCompositeKeys() // Update composite keys
                    
                    currentData.value = request
                    return Transaction.success(currentData)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, currentData: DataSnapshot?) {
                    if (error != null) {
                        Log.e(TAG, "Transaction failed: ${error.message}", error.toException())
                        deferred.completeExceptionally(error.toException())
                    } else if (!committed) {
                        Log.w(TAG, "Transaction not committed (aborted or conflicted)")
                        deferred.completeExceptionally(IllegalStateException("Request already taken or no longer exists"))
                    } else {
                        Log.d(TAG, "Transaction committed successfully for request $requestId")
                        deferred.complete(true)
                    }
                }
            })
            
            // Wait for transaction to complete
            deferred.await()
        } catch (e: Exception) {
            Log.e(TAG, "Transaction error", e)
            throw IllegalStateException("Request already taken or no longer exists", e)
        }
        
        // Notify tenant that their request was accepted
        if (tenantId.isNotEmpty() && societyId.isNotEmpty()) {
            CoroutineScope(Dispatchers.IO).launch {
                ChefNotificationHelper.notifyTenantRequestAccepted(
                    tenantId = tenantId,
                    societyId = societyId,
                    chefName = chefName,
                    chefPhone = chefPhone,
                    foodDescription = foodDescription
                )
            }
        }
    }

    /**
     * Mark a request as completed
     */
    suspend fun markCompleted(requestId: String) {
        val requestRef = collectionRef.child(requestId)
        
        // Get request details before updating for notification
        val snapshot = requestRef.get().await()
        val request = snapshot.getValue(ChefRequest::class.java)
        
        if (request != null) {
            // Update status and composite keys
            request.status = "COMPLETED"
            request.updateCompositeKeys()
            requestRef.setValue(request).await()
            
            // Notify tenant that their request was completed
            CoroutineScope(Dispatchers.IO).launch {
                ChefNotificationHelper.notifyTenantRequestCompleted(
                    tenantId = request.tenantId,
                    societyId = request.societyId,
                    chefName = request.acceptedByChefName ?: "",
                    foodDescription = request.foodDescription
                )
            }
        }
    }
}
