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
import com.livein.tenant.home.data.model.CollectionItem
import com.livein.tenant.home.databinding.FragmentCollectionsBinding
import com.livein.tenant.home.databinding.ItemRvExpenseTrackerBinding
import com.livein.tenant.home.ui.viewmodels.CollectionsViewModel
import com.livein.tenant.shared.adapters.GenericAdapter
import com.livein.tenant.shared.components.PieChartView
import com.livein.tenant.shared.components.PieSlice
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class CollectionsFragment : Fragment() {

    private lateinit var binding: FragmentCollectionsBinding
    private lateinit var collectionsAdapter: GenericAdapter<CollectionItem>
    // Holds all fetched collection items.
    private var allCollectionItems: List<CollectionItem> = emptyList()
    // Holds the currently filtered list.
    private var currentFilteredItems: List<CollectionItem> = emptyList()
    private var isExpanded = false
    private lateinit var societyId: String

    private val viewModel: CollectionsViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentCollectionsBinding.inflate(inflater, container, false)
        societyId = SharedPrefManager.getString("societyId")
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupDropdown() // Set up the month selection dropdown
        setupCollectionsRecyclerView()
        setupViewMoreBtn()
        observeCollectionsData()
        viewModel.fetchCollections(societyId)
    }

    // Set up the dropdown to show all 12 months and default to the current month.
    private fun setupDropdown() {
        val months = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        val autoCompleteTextView = binding.dropdownSocietyName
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

    // Filter collection items by the selected month and update both RecyclerView and pie chart.
    private fun filterByMonth(selectedMonth: String) {
        // Update the current filtered items list.
        currentFilteredItems = getFilteredCollections(selectedMonth)
        // Update RecyclerView and view-more button.
        if (currentFilteredItems.size <= 2) {
            updateRecyclerView(currentFilteredItems)
            binding.btnViewMoreCollections.visibility = View.GONE
        } else {
            updateRecyclerView(currentFilteredItems.take(2))
            binding.btnViewMoreCollections.visibility = View.VISIBLE
        }
        isExpanded = false
        // Update the pie chart based on the filtered collections.
        updatePieChartForMonth()
        // Update empty placeholder visibility.
        updateEmptyPlaceholderVisibility()
    }

    // Checks if the filtered list is empty and shows/hides the empty placeholder accordingly.
    private fun updateEmptyPlaceholderVisibility() {
        if (currentFilteredItems.isEmpty()) {
            binding.imageViewEmptyCollection.visibility = View.VISIBLE
            binding.textViewEmptyCollection.visibility = View.VISIBLE
        } else {
            binding.imageViewEmptyCollection.visibility = View.INVISIBLE
            binding.textViewEmptyCollection.visibility = View.INVISIBLE
        }
    }

    // Returns only those CollectionItem objects whose date (in "dd-MM-yyyy" format) falls in the given month.
    private fun getFilteredCollections(selectedMonth: String): List<CollectionItem> {
        val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.getDefault())
        val monthFormat = SimpleDateFormat("MMMM", Locale.getDefault())
        val calendar = Calendar.getInstance()
        val currentYear = calendar.get(Calendar.YEAR)
        return allCollectionItems.filter { collection ->
            try {
                val date = dateFormat.parse(collection.date)
                calendar.time = date
                val itemYear = calendar.get(Calendar.YEAR)
                val monthName = monthFormat.format(date)
                monthName.equals(selectedMonth, ignoreCase = true) && itemYear == currentYear
            } catch (e: Exception) {
                Log.e("CollectionsFragment", "Error parsing date: ${collection.date}", e)
                false
            }
        }
    }


    // Aggregates the filtered collection items into PieSlice objects.
    // Groups items by type and sums their amounts.
    private fun updatePieChartForMonth() {
        val pieSliceMap: Map<String, Double> = currentFilteredItems.groupBy { it.type }
            .mapValues { entry ->
                // Remove the currency symbol (₹), commas, and extra spaces before converting.
                val parsedValues = entry.value.map {
                    it.amount.replace("₹", "").replace(",", "").trim().toDoubleOrNull()
                }
                val sum = parsedValues.mapNotNull { it }.sum()
                Log.d("CollectionsFragment", "Type: ${entry.key}, Amounts: $parsedValues, Sum: $sum")
                sum
            }
        val slices = pieSliceMap.map { (type, sum) ->
            // Create a PieSlice with the sum converted to a String.
            PieSlice(label = type, amount = sum.toString())
        }
        Log.d("CollectionsFragment", "Pie slices: $slices")
        binding.pieChartCollections.setData(slices)
    }

    private fun observeCollectionsData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.collectionsData.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            // Optionally, show a loading indicator.
                        }
                        is Resource.Success -> {
                            val data = resource.data
                            // Save complete list locally.
                            allCollectionItems = data.collectionItems
                            // Automatically filter using the default (current) month.
                            val defaultMonth = binding.dropdownSocietyName.text.toString()
                            currentFilteredItems = getFilteredCollections(defaultMonth)
                            if (currentFilteredItems.size <= 2) {
                                updateRecyclerView(currentFilteredItems)
                                binding.btnViewMoreCollections.visibility = View.GONE
                            } else {
                                updateRecyclerView(currentFilteredItems.take(2))
                                binding.btnViewMoreCollections.visibility = View.VISIBLE
                            }
                            // Update the pie chart based on the default month's data.
                            updatePieChartForMonth()
                            // Update empty placeholder visibility.
                            updateEmptyPlaceholderVisibility()
                        }
                        is Resource.Error -> {
                            Toast.makeText(
                                context,
                                "Failed to fetch collections data: ${resource.message}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }
        }
    }

    private fun setupViewMoreBtn() {
        binding.btnViewMoreCollections.setOnClickListener {
            if (isExpanded) {
                animateRecyclerViewHeight(binding.rvCollections, 2)
                binding.btnViewMoreCollections.text = "View more"
            } else {
                animateRecyclerViewHeight(binding.rvCollections, currentFilteredItems.size)
                binding.btnViewMoreCollections.text = "View less"
            }
            isExpanded = !isExpanded
        }
    }

    private fun animateRecyclerViewHeight(recyclerView: RecyclerView, itemCount: Int) {
        val initialHeight = recyclerView.measuredHeight
        // Update adapter data based on the required item count.
        collectionsAdapter.data = if (itemCount == 2) currentFilteredItems.take(2) else currentFilteredItems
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

    private fun updateRecyclerView(items: List<CollectionItem>) {
        collectionsAdapter.data = items
    }

    private fun setupCollectionsRecyclerView() {
        collectionsAdapter = GenericAdapter(
            context = requireContext(),
            layoutResId = R.layout.item_rv_expense_tracker,
            onBind = { view, item, _ ->
                val bindingItem = ItemRvExpenseTrackerBinding.bind(view)
                bindingItem.textFinancialType.text = item.type
                bindingItem.textFinancialPersonName.text = item.from
                bindingItem.textFinancialDate.text = item.date
                bindingItem.textFinancialAmount.text = item.amount
            },
            onItemClick = { collectionItem ->
                // Optionally handle collection item clicks.
            }
        )
        binding.rvCollections.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = collectionsAdapter
        }
    }
}
