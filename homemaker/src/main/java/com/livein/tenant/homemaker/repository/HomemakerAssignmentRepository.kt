package com.livein.tenant.homemaker.repository

import android.util.Log
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.livein.tenant.homemaker.model.HomemakerAssignment
import kotlinx.coroutines.tasks.await

/**
 * Repository for homemaker assignments from Firebase Realtime Database
 * Path: homemaker_assignments/{homemakerUid}/{yyyy-MM-dd}/{assignmentId}
 */
class HomemakerAssignmentRepository {
    
    private val database: DatabaseReference = 
        FirebaseDatabase.getInstance().getReference("homemaker_assignments")
    
    companion object {
        private const val TAG = "HomemakerAssignmentRepo"
    }
    
    /**
     * Fetch assignments for a specific date
     * @param homemakerUid The homemaker's user ID
     * @param date Date in yyyy-MM-dd format
     * @return Result containing list of assignments
     */
    suspend fun getAssignmentsForDate(
        homemakerUid: String, 
        date: String
    ): Result<List<HomemakerAssignment>> {
        return try {
            Log.d(TAG, "Fetching assignments for homemaker: $homemakerUid, date: $date")
            
            val snapshot = database
                .child(homemakerUid)
                .child(date)
                .get()
                .await()
            
            if (snapshot.exists()) {
                val assignments = mutableListOf<HomemakerAssignment>()
                
                snapshot.children.forEach { child ->
                    val assignment = child.getValue(HomemakerAssignment::class.java)
                    if (assignment != null) {
                        // Set the ID from the Firebase key
                        assignment.id = child.key ?: ""
                        assignments.add(assignment)
                        Log.d(TAG, "Loaded assignment: ${assignment.id}, child: ${assignment.childName}, status: ${assignment.status}")
                    }
                }
                
                Log.d(TAG, "Successfully loaded ${assignments.size} assignments")
                Result.success(assignments)
            } else {
                Log.d(TAG, "No assignments found for date: $date")
                Result.success(emptyList())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching assignments", e)
            Result.failure(e)
        }
    }
    
    /**
     * Update assignment status
     * @param homemakerUid The homemaker's user ID
     * @param date Date in yyyy-MM-dd format
     * @param assignmentId The assignment ID
     * @param newStatus The new status value
     * @return Result indicating success or failure
     */
    suspend fun updateAssignmentStatus(
        homemakerUid: String,
        date: String,
        assignmentId: String,
        newStatus: String
    ): Result<Boolean> {
        return try {
            Log.d(TAG, "Updating assignment $assignmentId to status: $newStatus")
            
            database
                .child(homemakerUid)
                .child(date)
                .child(assignmentId)
                .child("status")
                .setValue(newStatus)
                .await()
            
            Log.d(TAG, "Successfully updated assignment status")
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "Error updating assignment status", e)
            Result.failure(e)
        }
    }
}
