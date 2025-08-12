package com.livein.tenant.home.data.repository.impl

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.home.data.model.ExpenseItem
import com.livein.tenant.home.data.model.ExpensesData
import com.livein.tenant.home.domain.repository.ExpensesRepository
import com.livein.tenant.shared.components.PieSlice
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class ExpenseRepositoryImpl : ExpensesRepository {
    override fun getExpenses(societyId: String): Flow<Resource<ExpensesData>> = callbackFlow {
        // Emit a loading state immediately.
        trySend(Resource.Loading)

        val ref = FirebaseDatabase.getInstance().getReference("expenses").child(societyId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val aggregatedData = mutableMapOf<String, Double>()
                val expenseItems = mutableListOf<ExpenseItem>()
                snapshot.children.forEach { child ->
                    val type = child.child("type").getValue(String::class.java)
                    val beneficiary = child.child("beneficiary").getValue(String::class.java)
                    val date = child.child("date").getValue(String::class.java)
                    val amount = child.child("amount").getValue(String::class.java)?.toDoubleOrNull()

                    if (type != null && amount != null) {
                        // Aggregate amounts for the same type.
                        aggregatedData[type] = (aggregatedData[type] ?: 0.0) + amount
                    }
                    if (type != null && beneficiary != null && date != null && amount != null) {
                        expenseItems.add(ExpenseItem(type, beneficiary, date, "₹ $amount"))
                    }
                }

                val pieSlices = aggregatedData.map { (type, amount) ->
                    PieSlice(type, amount.toString())
                }
                val expensesData = ExpensesData(expenseItems, pieSlices)
                trySend(Resource.Success(expensesData))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }
}
