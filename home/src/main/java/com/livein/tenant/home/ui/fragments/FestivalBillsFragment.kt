package com.livein.tenant.home.ui.fragments

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.databinding.FragmentFestivalBillsBinding
import com.livein.tenant.home.databinding.ItemRvExpenseTrackerBinding
import com.livein.tenant.shared.adapters.GenericAdapter
import java.util.Calendar
import java.util.Locale

class FestivalBillsFragment : Fragment() {

    private var _binding: FragmentFestivalBillsBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var societyId: String
    
    // Cache for festivals: Key = Unique ID, Value = Pair(Festival Name, Year, Total Collections)
    private val festivalDataMap = mutableMapOf<String, FestivalData>()
    
    private var selectedFestivalId: String? = null
    
    // We can reuse the ItemRvExpenseTrackerBinding from the home module
    private lateinit var expensesAdapter: GenericAdapter<Map<String, Any>>

    data class FestivalData(val name: String, val year: String, val totalCollections: Double)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFestivalBillsBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupExpensesRecyclerView()
        setupYearDropdown()
        fetchFestivalCollections()
    }

    private fun setupExpensesRecyclerView() {
        expensesAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_expense_tracker,
            onBind = { view, item, _ ->
                val bindingItem = ItemRvExpenseTrackerBinding.bind(view)
                bindingItem.textFinancialType.text = item["title"] as? String ?: ""
                bindingItem.textFinancialPersonName.text = "Vendor" // Can be added to DB if needed
                bindingItem.textFinancialDate.text = item["date"] as? String ?: ""
                
                val amount = item["amount"] as? Double ?: 0.0
                bindingItem.textFinancialAmount.text = "₹${formatAmount(amount)}"
            },
            onItemClick = {}
        )
        binding.rvFestivalExpenses.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = expensesAdapter
        }
        
        // Hide summary initially
        binding.cardSummary.visibility = View.GONE
        binding.tvExpensesHeader.visibility = View.GONE
    }

    private fun setupYearDropdown() {
        val currentYearStr = Calendar.getInstance().get(Calendar.YEAR).toString()
        val currentYear = java.lang.Math.max(2026, Calendar.getInstance().get(Calendar.YEAR))
        val maxYear = java.lang.Math.max(currentYear, 2035)
        val years = (2026..maxYear).map { it.toString() }
        
        val yearAutoCompleteTextView = binding.dropdownFestivalYear
        val yearAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, years)
        yearAutoCompleteTextView.setAdapter(yearAdapter)
        yearAutoCompleteTextView.setText(currentYearStr, false)

        yearAutoCompleteTextView.setOnItemClickListener { _, _, _, _ ->
            updateFestivalDropdown()
        }
        
        binding.dropdownFestivalName.setOnItemClickListener { _, _, _, _ ->
            handleFestivalSelection()
        }
    }

    private fun fetchFestivalCollections() {
        val dbRef = FirebaseDatabase.getInstance().getReference("festival_collections").child(societyId)
        
        dbRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                festivalDataMap.clear()
                for (festivalSnapshot in snapshot.children) {
                    val festivalId = festivalSnapshot.key ?: continue
                    val name = festivalSnapshot.child("festival name").getValue(String::class.java) ?: continue
                    val year = festivalSnapshot.child("year").getValue(String::class.java) ?: continue
                    
                    // Parse total_collections safely whether it's stored as an Int, Double, or String
                    val totalCollectionsObj = festivalSnapshot.child("total_collections").value
                    val totalCollections = when (totalCollectionsObj) {
                        is Number -> totalCollectionsObj.toDouble()
                        is String -> totalCollectionsObj.toDoubleOrNull() ?: 0.0
                        else -> 0.0
                    }
                    
                    festivalDataMap[festivalId] = FestivalData(name, year, totalCollections)
                }
                updateFestivalDropdown()
                handleFestivalSelection() // Re-trigger if one is already selected
            }

            override fun onCancelled(error: DatabaseError) {
                if (context != null) {
                    Toast.makeText(requireContext(), "Failed to fetch collections: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }

    private fun updateFestivalDropdown() {
        if (!::societyId.isInitialized || _binding == null) return
        
        val selectedYearStr = binding.dropdownFestivalYear.text.toString()
        val festivalAutoCompleteTextView = binding.dropdownFestivalName
        
        val festivalsForYear = festivalDataMap.values
            .filter { it.year == selectedYearStr }
            .map { it.name }
            .distinct()
        
        if (context != null) {
            val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, festivalsForYear)
            festivalAutoCompleteTextView.setAdapter(adapter)
            
            // Clear current selection if it doesn't match the new year's festivals
            val currentFestivalSelection = festivalAutoCompleteTextView.text.toString()
            if (!festivalsForYear.contains(currentFestivalSelection)) {
                festivalAutoCompleteTextView.setText("", false)
                selectedFestivalId = null
                binding.cardSummary.visibility = View.GONE
                binding.tvExpensesHeader.visibility = View.GONE
                expensesAdapter.data = emptyList()
            }
        }
    }

    private fun handleFestivalSelection() {
        val selectedName = binding.dropdownFestivalName.text.toString()
        val selectedYear = binding.dropdownFestivalYear.text.toString()
        
        if (selectedName.isEmpty() || selectedYear.isEmpty()) return
        
        // Find the unique ID for the selected festival
        val entry = festivalDataMap.entries.find { it.value.name == selectedName && it.value.year == selectedYear }
        if (entry != null) {
            selectedFestivalId = entry.key
            fetchFestivalExpenses(entry.key, entry.value.totalCollections)
        }
    }

    private fun fetchFestivalExpenses(festivalId: String, totalCollections: Double) {
        val dbRef = FirebaseDatabase.getInstance().getReference("festival_expenses")
            .child(societyId).child(festivalId)
            
        dbRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                var totalExpenses = 0.0
                val expensesList = mutableListOf<Map<String, Any>>()
                
                for (expenseSnapshot in snapshot.children) {
                    val amountObj = expenseSnapshot.child("amount").value
                    val amount = when (amountObj) {
                        is Number -> amountObj.toDouble()
                        is String -> amountObj.toDoubleOrNull() ?: 0.0
                        else -> 0.0
                    }
                    totalExpenses += amount
                    
                    val title = expenseSnapshot.child("title").getValue(String::class.java) ?: "Unknown"
                    val date = expenseSnapshot.child("date").getValue(String::class.java) ?: ""
                    expensesList.add(mapOf("title" to title, "amount" to amount, "date" to date))
                }
                
                val remainingAmount = totalCollections - totalExpenses
                updateSummaryUI(totalCollections, totalExpenses, remainingAmount, expensesList)
            }

            override fun onCancelled(error: DatabaseError) {
                if (context != null) {
                    Toast.makeText(requireContext(), "Failed to fetch expenses: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            }
        })
    }
    
    private fun updateSummaryUI(collections: Double, expenses: Double, remaining: Double, expensesList: List<Map<String, Any>>) {
        if (_binding == null) return
        
        binding.cardSummary.visibility = View.VISIBLE
        binding.tvExpensesHeader.visibility = View.VISIBLE
        
        binding.tvFestivalCollections.text = "₹${formatAmount(collections)}"
        binding.tvFestivalExpenses.text = "₹${formatAmount(expenses)}"
        binding.tvFestivalRemaining.text = "₹${formatAmount(remaining)}"
        
        expensesAdapter.data = expensesList
    }

    private fun formatAmount(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            String.format(Locale.getDefault(), "%,.0f", amount)
        } else {
            String.format(Locale.getDefault(), "%,.2f", amount)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
