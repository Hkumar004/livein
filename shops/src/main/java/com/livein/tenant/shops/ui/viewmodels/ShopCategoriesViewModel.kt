package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import com.livein.tenant.shops.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ShopCategoriesViewModel : ViewModel() {
    
    private val _categories = MutableStateFlow<List<String>>(emptyList())
    val categories: StateFlow<List<String>> = _categories
    
    fun loadCategories(context: android.content.Context) {
        // Load new catalog_types array instead of old shop_categories
        val catalogTypesArray = context.resources.getStringArray(R.array.catalog_types)
        _categories.value = catalogTypesArray.toList()
    }
}

