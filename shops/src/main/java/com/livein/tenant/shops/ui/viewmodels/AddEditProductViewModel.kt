package com.livein.tenant.shops.ui.viewmodels

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.data.model.ProductVariant
import com.livein.tenant.shops.domain.usecase.AddProductUseCase
import com.livein.tenant.shops.domain.usecase.UpdateProductUseCase
import com.livein.tenant.shops.domain.usecase.GetProductDetailsUseCase
import com.livein.tenant.shops.domain.usecase.GetShopDetailsUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class AddEditProductViewModel : ViewModel() {

    // Direct instantiation as per existing project pattern
    private val repository = ShopRepositoryImpl()
    private val addProductUseCase = AddProductUseCase(repository)
    private val updateProductUseCase = UpdateProductUseCase(repository)
    private val getProductDetailsUseCase = GetProductDetailsUseCase(repository)
    private val getShopDetailsUseCase = GetShopDetailsUseCase(repository)

    private val _saveResult = MutableStateFlow<Resource<Unit>>(Resource.Success(Unit))
    val saveResult: StateFlow<Resource<Unit>> = _saveResult

    private val _productDetails = MutableStateFlow<Resource<Product>>(Resource.Success(Product()))
    val productDetails: StateFlow<Resource<Product>> = _productDetails

    private val _variantsDraft = MutableStateFlow<List<ProductVariant>>(emptyList())
    val variantsDraft: StateFlow<List<ProductVariant>> = _variantsDraft

    // Original variants loaded for edit mode; used to compute delete/update/add diffs
    private val _originalVariants = MutableStateFlow<List<ProductVariant>>(emptyList())

    private val _shopDetails = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shopDetails: StateFlow<Resource<Shop>> = _shopDetails

    private var isInitialState = true

    /**
     * Determines the product model based on catalog type
     * Returns: "E_COMMERCE", "SERVICE", or "CLASSIFIED"
     */
    fun getProductModelForCatalogType(catalogType: String): String {
        return when (catalogType) {
            "Iron Clothes" -> "SERVICE"
            "Rentals", "Used Cars", "Travels" -> "CLASSIFIED"
            "Bakery", "Nuts", "Ladies Fashions", "Mens Fashion", "Kids Fashion", 
            "Vegetables", "Restaurant Section", "Flowers" -> "E_COMMERCE"
            else -> "E_COMMERCE" // Default to E_COMMERCE for unknown types
        }
    }

    fun fetchShopDetails(shopId: String) {
        viewModelScope.launch {
            getShopDetailsUseCase(shopId).collect { resource ->
                _shopDetails.value = resource
            }
        }
    }

    fun addVariantDraft(name: String, price: Double, isAvailable: Boolean = true) {
        val newList = _variantsDraft.value.toMutableList()
        newList.add(ProductVariant(name = name.trim(), price = price, isAvailable = isAvailable))
        _variantsDraft.value = newList
    }

    fun removeVariantDraft(index: Int) {
        if (index in _variantsDraft.value.indices) {
            val newList = _variantsDraft.value.toMutableList()
            newList.removeAt(index)
            _variantsDraft.value = newList
        }
    }

    fun updateVariantDraft(index: Int, name: String, price: Double, isAvailable: Boolean = true) {
        if (index in _variantsDraft.value.indices) {
            val newList = _variantsDraft.value.toMutableList()
            val existing = newList[index]
            newList[index] = existing.copy(name = name.trim(), price = price, isAvailable = isAvailable)
            _variantsDraft.value = newList
        }
    }

    fun fetchProductDetails(shopId: String, productId: String) {
        viewModelScope.launch {
            getProductDetailsUseCase(shopId, productId).collect { resource ->
                _productDetails.value = resource
            }
        }
    }

    fun loadVariantsForEdit(productId: String) {
        viewModelScope.launch {
            repository.getProductVariants(productId).collect { resource ->
                if (resource is Resource.Success) {
                    // Initialize drafts and originals with current variants only once on initial load
                    if (_originalVariants.value.isEmpty() && _variantsDraft.value.isEmpty()) {
                        _variantsDraft.value = resource.data
                        _originalVariants.value = resource.data
                    } else {
                        // If user already started editing, don't overwrite drafts; keep originals updated though
                        _originalVariants.value = resource.data
                    }
                }
            }
        }
    }

    fun saveProduct(
        shopId: String,
        existingProduct: Product?,
        name: String,
        description: String,
        price: String, // Kept for backward compatibility but not used
        imageUri: Uri?,
        category: String = "" // Optional category
    ) {
        // Validation
        if (name.isBlank()) {
            _saveResult.value = Resource.Error("Product name is required")
            return
        }

        if (description.isBlank()) {
            _saveResult.value = Resource.Error("Product description is required")
            return
        }

        // Price validation removed - price is now stored on ProductVariant, not Product
        // For CLASSIFIED products, price will be handled in CreateListingFragment
        //
        // NOTE: Product image is now OPTIONAL for both new and existing products.
        // If no image is provided, the product will be created/updated without an image.

        viewModelScope.launch {
            isInitialState = false
            _saveResult.value = Resource.Loading

            // Get catalog type from shop to determine product model
            val shopResource = _shopDetails.value
            val catalogType = if (shopResource is Resource.Success) {
                shopResource.data.catalogType
            } else {
                ""
            }
            val productModel = getProductModelForCatalogType(catalogType)

            val product = Product(
                productId = existingProduct?.productId ?: "",
                shopId = shopId,
                productName = name.trim(),
                productImage = existingProduct?.productImage ?: "",
                description = description.trim(),
                productModel = productModel,
                category = category.trim() // Optional category
            )

            val result = if (existingProduct != null) {
                // Update existing product
                val updateRes = updateProductUseCase(product, imageUri)
                // If update succeeded and product is E_COMMERCE, sync variants
                if (updateRes is Resource.Success && product.productModel == "E_COMMERCE") {
                    try {
                        val drafts = _variantsDraft.value
                        val originals = _originalVariants.value
                        val draftsById = drafts.associateBy { it.variantId }
                        val originalsById = originals.associateBy { it.variantId }

                        // Add or update
                        for (draft in drafts) {
                            if (draft.variantId.isBlank()) {
                                // New variant - preserve isAvailable from draft
                                repository.addProductVariant(
                                    draft.copy(
                                        productId = existingProduct.productId,
                                        shopId = existingProduct.shopId,
                                        stock = draft.stock.takeIf { it >= 0 } ?: 0,
                                        isAvailable = draft.isAvailable // Explicitly preserve availability
                                    )
                                )
                            } else {
                                // Existing -> update if changed
                                val original = originalsById[draft.variantId]
                                if (original == null ||
                                    original.name != draft.name ||
                                    original.price != draft.price ||
                                    original.stock != draft.stock ||
                                    original.isAvailable != draft.isAvailable
                                ) {
                                    repository.updateProductVariant(
                                        draft.copy(
                                            productId = existingProduct.productId,
                                            shopId = existingProduct.shopId,
                                            isAvailable = draft.isAvailable // Explicitly preserve availability
                                        )
                                    )
                                }
                            }
                        }
                        // Delete
                        for (original in originals) {
                            if (!draftsById.containsKey(original.variantId)) {
                                if (original.variantId.isNotBlank()) {
                                    repository.deleteProductVariant(existingProduct.productId, original.variantId)
                                }
                            }
                        }
                        Resource.Success(Unit)
                    } catch (e: Exception) {
                        Resource.Error("Failed to sync variants: ${e.message}")
                    }
                } else {
                    updateRes
                }
            } else {
                // Add new product
                // Create product first and get productId
                val addResult = addProductUseCase(product, imageUri)
                if (addResult is com.livein.tenant.core.utils.Resource.Success) {
                    val createdProductId = addResult.data
                    // Save variants if any
                    val shopIdFinal = shopId
                    val variants = _variantsDraft.value
                    if (variants.isNotEmpty()) {
                        variants.forEach { draft ->
                            // Fill linkage fields and default stock, preserve isAvailable
                            val variant = draft.copy(
                                productId = createdProductId,
                                shopId = shopIdFinal,
                                stock = draft.stock.takeIf { it >= 0 } ?: 0,
                                isAvailable = draft.isAvailable // Explicitly preserve availability
                            )
                            // Fire and forget; errors will surface via repository logs
                            launch { repository.addProductVariant(variant) }
                        }
                    }
                    // Convert Resource<String> to Resource<Unit>
                    com.livein.tenant.core.utils.Resource.Success(Unit)
                } else if (addResult is com.livein.tenant.core.utils.Resource.Error) {
                    // Convert error Resource<String> to Resource<Unit>
                    com.livein.tenant.core.utils.Resource.Error(addResult.message)
                } else {
                    // Handle unexpected Loading or other states
                    com.livein.tenant.core.utils.Resource.Error("Failed to add product")
                }
            }

            _saveResult.value = result
        }
    }

    fun isInitialState(): Boolean = isInitialState

    fun resetState() {
        isInitialState = true
        _saveResult.value = Resource.Success(Unit)
    }
}
