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
        observeExpensesData()
        viewModel.fetchExpenses(societyId)
    }

    // Set up the dropdown to show all 12 months and default to the current month.
    private fun setupDropdown() {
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

    // Returns only those ExpenseItem objects whose date (in "dd-MM-yyyy" format) falls in the given month.
    private fun getFilteredExpenses(selectedMonth: String): List<ExpenseItem> {
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val currentYear = calendar.get(Calendar.YEAR)
        return allExpenseItems.filter { expense ->
            try {
                val date = dateFormat.parse(expense.date)
                calendar.time = date
                val itemYear = calendar.get(Calendar.YEAR)
                val monthName = monthFormat.format(date)
                monthName.equals(selectedMonth, ignoreCase = true) && itemYear == currentYear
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
