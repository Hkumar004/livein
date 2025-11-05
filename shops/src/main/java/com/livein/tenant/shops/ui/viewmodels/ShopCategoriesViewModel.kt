package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.ViewModel
import com.livein.tenant.shops.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ShopCategoriesViewModel : ViewModel() {
    
    private val _categories = MutableStateFlow<List<String>>(emptyList())
    val categories: StateFlow<List<String>> = _categories
    
    fun loadCategories(context: android.content.Context) {
        val categoriesArray = context.resources.getStringArray(R.array.shop_categories)
        _categories.value = categoriesArray.toList()
    }
}

