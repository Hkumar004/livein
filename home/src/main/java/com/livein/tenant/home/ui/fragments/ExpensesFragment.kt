package com.livein.tenant.home.ui.fragments

import android.animation.ValueAnimator
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.core.animation.doOnEnd
import androidx.core.view.doOnPreDraw
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.home.R
import com.livein.tenant.home.data.model.ExpenseItem
import com.livein.tenant.home.databinding.FragmentExpensesBinding
import com.livein.tenant.home.databinding.ItemRvExpenseTrackerBinding
import com.livein.tenant.home.ui.viewmodels.ExpensesViewModel
import com.livein.tenant.home.ui.viewmodels.CollectionsViewModel
import com.livein.tenant.home.data.model.CollectionItem
import com.livein.tenant.shared.adapters.GenericAdapter
import com.livein.tenant.shared.components.PieChartView
import com.livein.tenant.shared.components.PieSlice
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExpensesFragment : Fragment() {

    private lateinit var binding: FragmentExpensesBinding
    private lateinit var expensesAdapter: GenericAdapter<ExpenseItem>
    // Store all expense items fetched from Firebase.
    private var allExpenseItems: List<ExpenseItem> = emptyList()
    // Holds the currently filtered expense items.
    private var currentFilteredExpenseItems: List<ExpenseItem> = emptyList()
    private var isExpanded = false

    private lateinit var societyId: String
    private lateinit var userId: String
    private lateinit var userName: String
    private lateinit var flatDetails: String

    private val viewModel: ExpensesViewModel by viewModels()
    private val collectionsViewModel: CollectionsViewModel by viewModels()
    private var allCollectionItems: List<CollectionItem> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentExpensesBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        userId = SharedPrefManager.getString("userId")
        userName = SharedPrefManager.getString("userName")
        flatDetails = SharedPrefManager.getString("flatDetails")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupDropdown() // Set up month selection dropdown
        setupExpensesRecyclerView()
        setupViewMoreBtn()
        setupFab()
        observeExpensesData()
        observeCollectionsData()
        viewModel.fetchExpenses(societyId)
        collectionsViewModel.fetchCollections(societyId)
    }

    // Set up the dropdowns to show all 12 months and years starting from 2026.
    private fun setupDropdown() {
        val currentYearStr = Calendar.getInstance().get(Calendar.YEAR).toString()
        val currentYear = java.lang.Math.max(2026, Calendar.getInstance().get(Calendar.YEAR))
        val maxYear = java.lang.Math.max(currentYear, 2035)
        val years = (2026..maxYear).map { it.toString() }
        val yearAutoCompleteTextView = binding.dropdownExpensesYear
        val yearAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, years)
        yearAutoCompleteTextView.setAdapter(yearAdapter)
        yearAutoCompleteTextView.setText(currentYearStr, false)
        
        yearAutoCompleteTextView.setOnItemClickListener { _, _, _, _ ->
            val currentMonth = binding.dropdownExpensesMonth.text.toString()
            if (currentMonth.isNotEmpty()) {
                filterByMonth(currentMonth)
                updateSummaries()
            }
        }

        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        // Assume binding.dropdownExpensesMonth exists in your updated layout.
        val autoCompleteTextView = binding.dropdownExpensesMonth
        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, months)
        autoCompleteTextView.setAdapter(adapter)

        // Set default selection to the current month.
        val currentMonth = SimpleDateFormat("MMMM", Locale.getDefault()).format(Date())
        autoCompleteTextView.setText(currentMonth, false)

        autoCompleteTextView.setOnItemClickListener { _, _, position, _ ->
            val selectedMonth = months[position]
            filterByMonth(selectedMonth)
            updateSummaries()
        }
    }

    // Filter expense items by the selected month and update both RecyclerView and pie chart.
    private fun filterByMonth(selectedMonth: String) {
        currentFilteredExpenseItems = getFilteredExpenses(selectedMonth)
        if (currentFilteredExpenseItems.size <= 2) {
            updateRecyclerView(currentFilteredExpenseItems)
            binding.btnViewMoreExpenses.visibility = View.GONE
        } else {
            updateRecyclerView(currentFilteredExpenseItems.take(2))
            binding.btnViewMoreExpenses.visibility = View.VISIBLE
        }
        isExpanded = false
        updatePieChartForExpenses()
        updateEmptyPlaceholderVisibility()
    }

    // Updates empty placeholder visibility if no filtered expense items exist.
    private fun updateEmptyPlaceholderVisibility() {
        if (currentFilteredExpenseItems.isEmpty()) {
            binding.imageViewEmptyExpense.visibility = View.VISIBLE
            binding.textViewEmptyExpense.visibility = View.VISIBLE
        } else {
            binding.imageViewEmptyExpense.visibility = View.INVISIBLE
            binding.textViewEmptyExpense.visibility = View.INVISIBLE
        }
    }

    // Returns only those ExpenseItem objects whose date (in "dd-MM-yyyy" format) falls in the given month and year.
    private fun getFilteredExpenses(selectedMonth: String): List<ExpenseItem> {
        val selectedYearStr = binding.dropdownExpensesYear.text.toString()
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
        val calendar = Calendar.getInstance()
        return allExpenseItems.filter { expense ->
            try {
                val date = dateFormat.parse(expense.date)
                if (date != null) {
                    calendar.time = date
                    val itemYear = calendar.get(Calendar.YEAR).toString()
                    val monthName = monthFormat.format(date)
                    monthName.equals(selectedMonth, ignoreCase = true) && itemYear == selectedYearStr
                } else false
            } catch (e: Exception) {
                Log.e("ExpensesFragment", "Error parsing date: ${expense.date}", e)
                false
            }
        }
    }


    // Aggregates the filtered expense items into PieSlice objects.
    // Groups items by type and sums their amounts.
    private fun updatePieChartForExpenses() {
        val pieSliceMap: Map<String, Double> = currentFilteredExpenseItems.groupBy { it.type }
            .mapValues { entry ->
                // Remove currency symbol (₹), commas, and extra spaces before converting.
                val parsedValues = entry.value.map {
                    it.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
                }
                val sum = parsedValues.mapNotNull { it }.sum()
                Log.d("ExpensesFragment", "Type: ${entry.key}, Amounts: $parsedValues, Sum: $sum")
                sum
            }
        val slices = pieSliceMap.map { (type, sum) ->
            PieSlice(label = type, amount = sum.toString())
        }
        Log.d("ExpensesFragment", "Pie slices: $slices")
        binding.pieChartExpenses.setData(slices)
    }

    private fun observeExpensesData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.expensesData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally, show a loading indicator.
                        }
                        is Resource.Success -> {
                            val data = resource.data
                            // Update the pie chart with full data (if available) as a fallback.
                            if (data.pieSlices.isNotEmpty()) {
                                binding.pieChartExpenses.setData(data.pieSlices)
                            } else {
                                Toast.makeText(context, "No expenses data available.", Toast.LENGTH_SHORT).show()
                            }
                            // Save complete list locally.
                            allExpenseItems = data.expenseItems
                            // Automatically filter using the default (current) month.
                            val defaultMonth = binding.dropdownExpensesMonth.text.toString()
                            currentFilteredExpenseItems = getFilteredExpenses(defaultMonth)
                            if (currentFilteredExpenseItems.size <= 2) {
                                updateRecyclerView(currentFilteredExpenseItems)
                                binding.btnViewMoreExpenses.visibility = View.GONE
                            } else {
                                updateRecyclerView(currentFilteredExpenseItems.take(2))
                                binding.btnViewMoreExpenses.visibility = View.VISIBLE
                            }
                            updatePieChartForExpenses()
                            updateEmptyPlaceholderVisibility()
                            updateSummaries()
                        }
                        is Resource.Error -> {
                            Toast.makeText(
                                context,
                                "Failed to fetch expenses data: ${resource.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    private fun observeCollectionsData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                collectionsViewModel.collectionsData.collect { resource ->
                    when (resource) {
                        is Resource.Success -> {
                            allCollectionItems = resource.data.collectionItems
                            updateSummaries()
                        }
                        is Resource.Error -> {
                            Log.e("ExpensesFragment", "Failed to fetch collections: ${resource.message}")
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    private fun updateSummaries() {
        if (!::binding.isInitialized) return
        val selectedMonth = binding.dropdownExpensesMonth.text.toString()
        val selectedYearStr = binding.dropdownExpensesYear.text.toString()
        if (selectedMonth.isEmpty() || selectedYearStr.isEmpty()) return

        var monthlyExpenses = 0.0
        var monthlyCollections = 0.0
        var yearlyExpenses = 0.0
        var yearlyCollections = 0.0

        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
        val calendar = Calendar.getInstance()

        // Expenses
        allExpenseItems.forEach { expense ->
            try {
                val date = dateFormat.parse(expense.date)
                if (date != null) {
                    calendar.time = date
                    val itemYear = calendar.get(Calendar.YEAR).toString()
                    val monthName = monthFormat.format(date)
                    val amt = expense.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0
                    
                    if (itemYear == selectedYearStr) {
                        yearlyExpenses += amt
                        if (monthName.equals(selectedMonth, ignoreCase = true)) {
                            monthlyExpenses += amt
                        }
                    }
                }
            } catch (e: Exception) { }
        }

        // Collections
        allCollectionItems.forEach { collection ->
            try {
                val date = dateFormat.parse(collection.date)
                if (date != null) {
                    calendar.time = date
                    val itemYear = calendar.get(Calendar.YEAR).toString()
                    val monthName = monthFormat.format(date)
                    val amt = collection.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull() ?: 0.0
                    
                    if (itemYear == selectedYearStr) {
                        yearlyCollections += amt
                        if (monthName.equals(selectedMonth, ignoreCase = true)) {
                            monthlyCollections += amt
                        }
                    }
                }
            } catch (e: Exception) { }
        }

        val monthlyRemaining = monthlyCollections - monthlyExpenses
        val yearlyRemaining = yearlyCollections - yearlyExpenses

        binding.tvMonthlyExpenses.text = "₹${formatAmount(monthlyExpenses)}"
        binding.tvMonthlyCollections.text = "₹${formatAmount(monthlyCollections)}"
        binding.tvMonthlyRemaining.text = "₹${formatAmount(monthlyRemaining)}"
        
        binding.tvYearlyExpenses.text = "₹${formatAmount(yearlyExpenses)}"
        binding.tvYearlyCollections.text = "₹${formatAmount(yearlyCollections)}"
        binding.tvYearlyRemaining.text = "₹${formatAmount(yearlyRemaining)}"
    }

    private fun formatAmount(amount: Double): String {
        return if (amount % 1.0 == 0.0) {
            String.format(Locale.getDefault(), "%,.0f", amount)
        } else {
            String.format(Locale.getDefault(), "%,.2f", amount)
        }
    }

    private fun setupViewMoreBtn() {
        binding.btnViewMoreExpenses.setOnClickListener {
            if (isExpanded) {
                animateRecyclerViewHeight(binding.rvExpenses, 2)
                binding.btnViewMoreExpenses.text = "View more"
            } else {
                animateRecyclerViewHeight(binding.rvExpenses, currentFilteredExpenseItems.size)
                binding.btnViewMoreExpenses.text = "View less"
            }
            isExpanded = !isExpanded
        }
    }

    private fun setupFab() {
        binding.fabFestivalBills.setOnClickListener {
            val appNavigator = activity as? com.livein.tenant.core.navigation.AppNavigator
            appNavigator?.navigateTo(com.livein.tenant.core.navigation.Destination.FestivalBillsFragment)
        }
    }

    private fun animateRecyclerViewHeight(recyclerView: RecyclerView, itemCount: Int) {
        val initialHeight = recyclerView.measuredHeight
        updateRecyclerView(if (itemCount == 2) currentFilteredExpenseItems.take(2) else currentFilteredExpenseItems)
        recyclerView.doOnPreDraw {
            val targetHeight = recyclerView.measuredHeight
            recyclerView.layoutParams.height = initialHeight
            recyclerView.requestLayout()
            val animator = ValueAnimator.ofInt(initialHeight, targetHeight).apply {
                duration = 300
                addUpdateListener { animation ->
                    recyclerView.layoutParams.height = animation.animatedValue as Int
                    recyclerView.requestLayout()
                }
                doOnEnd {
                    recyclerView.layoutParams.height = LayoutParams.WRAP_CONTENT
                    recyclerView.requestLayout()
                    (recyclerView.parent as View).requestLayout()
                }
            }
            animator.start()
        }
    }

    private fun updateRecyclerView(items: List<ExpenseItem>) {
        expensesAdapter.data = items
    }

    private fun setupExpensesRecyclerView() {
        expensesAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_expense_tracker,
            onBind = { view, item, _ ->
                val bindingItem = ItemRvExpenseTrackerBinding.bind(view)
                bindingItem.textFinancialType.text = item.type
                bindingItem.textFinancialPersonName.text = item.beneficiary
                bindingItem.textFinancialDate.text = item.date
                bindingItem.textFinancialAmount.text = item.amount
            },
            onItemClick = { expenseItem ->
                // Optionally handle expense item click events.
            }
        )
        binding.rvExpenses.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = expensesAdapter
        }
    }
}
