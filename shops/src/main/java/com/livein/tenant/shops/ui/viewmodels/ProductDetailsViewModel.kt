package com.livein.tenant.shops.ui.viewmodels

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.ProductVariant
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.repository.impl.ShopRepositoryImpl
import com.livein.tenant.shops.domain.usecase.GetProductDetailsUseCase
import com.livein.tenant.shops.domain.usecase.GetShopDetailsUseCase
import com.livein.tenant.shops.domain.usecase.PlaceOrderUseCase
import com.livein.tenant.shops.domain.usecase.AddToCartUseCase
import com.livein.tenant.shops.domain.usecase.DeleteProductUseCase
import com.google.firebase.auth.FirebaseAuth
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class ProductDetailsViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val repository = ShopRepositoryImpl() // Direct instantiation as per project pattern
    private val getProductDetailsUseCase = GetProductDetailsUseCase(repository)
    private val getShopDetailsUseCase = GetShopDetailsUseCase(repository)
    private val placeOrderUseCase = PlaceOrderUseCase(repository)
    private val addToCartUseCase = AddToCartUseCase(repository)
    private val deleteProductUseCase = DeleteProductUseCase(repository)
    private val firebaseAuth = FirebaseAuth.getInstance()

    private val shopId = savedStateHandle.get<String>("shopId") ?: ""
    private val productId = savedStateHandle.get<String>("productId") ?: ""

    private val _product = MutableStateFlow<Resource<Product>>(Resource.Loading)
    val product: StateFlow<Resource<Product>> = _product

    private val _variants = MutableStateFlow<Resource<List<ProductVariant>>>(Resource.Success(emptyList()))
    val variants: StateFlow<Resource<List<ProductVariant>>> = _variants

    private val _selectedVariant: MutableStateFlow<ProductVariant?> = MutableStateFlow(null)
    val selectedVariant: StateFlow<ProductVariant?> = _selectedVariant

    private val _shop = MutableStateFlow<Resource<Shop>>(Resource.Loading)
    val shop: StateFlow<Resource<Shop>> = _shop

    private val _orderStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val orderStatus: StateFlow<Resource<Unit>> = _orderStatus

    private val _cartStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val cartStatus: StateFlow<Resource<Unit>> = _cartStatus

    private val _deleteStatus = MutableStateFlow<Resource<Unit>>(Resource.Loading)
    val deleteStatus: StateFlow<Resource<Unit>> = _deleteStatus

    private val _isUserAnyShopOwner = MutableStateFlow<Boolean?>(null) // null = not checked yet, true/false = checked
    val isUserAnyShopOwner: StateFlow<Boolean?> = _isUserAnyShopOwner

    // Computed property to check if current user is the owner of THIS specific shop
    val isShopOwner: Boolean
        get() {
            val currentUser = firebaseAuth.currentUser
            val shopResource = _shop.value
            val result = if (currentUser != null && shopResource is Resource.Success) {
                val isOwner = shopResource.data.ownerUserId == currentUser.uid
                Log.d("ProductDetailsViewModel", "Current user: ${currentUser.uid}, Shop owner: ${shopResource.data.ownerUserId}, Is owner: $isOwner")
                isOwner
            } else {
                Log.d("ProductDetailsViewModel", "Current user: ${currentUser?.uid}, Shop resource: $shopResource")
                false
            }
            return result
        }

    init {
        fetchProductDetails()
        fetchShopDetails()
        checkIfUserIsAnyShopOwner()
    }

    private fun checkIfUserIsAnyShopOwner() {
        viewModelScope.launch {
            val currentUser = firebaseAuth.currentUser
            if (currentUser == null) {
                _isUserAnyShopOwner.value = false
                return@launch
            }

            try {
                val userRef = com.google.firebase.database.FirebaseDatabase.getInstance()
                    .getReference("users")
                    .child(currentUser.uid)
                val snapshot = userRef.get().await()
                
                val roleRaw = (snapshot.child("role").getValue(String::class.java) ?: "").trim().lowercase()
                val statusRaw = (snapshot.child("status").getValue(String::class.java) ?: "").trim()
                val isApprovedShopOwner = (roleRaw == "shop_owner" && statusRaw.equals("Approved", ignoreCase = true))
                
                _isUserAnyShopOwner.value = isApprovedShopOwner
                Log.d("ProductDetailsViewModel", "User is any shop owner: $isApprovedShopOwner")
            } catch (e: Exception) {
                Log.e("ProductDetailsViewModel", "Error checking if user is shop owner", e)
                _isUserAnyShopOwner.value = false
            }
        }
    }

    private fun fetchProductDetails() {
        viewModelScope.launch {
            getProductDetailsUseCase(shopId, productId).collectLatest { resource ->
                _product.value = resource
                if (resource is Resource.Success) {
                    // Load variants for E_COMMERCE products
                    if (resource.data.productModel == "E_COMMERCE") {
                        loadVariants(resource.data.productId)
                    }
                }
            }
        }
    }

    private fun loadVariants(productId: String) {
        viewModelScope.launch {
            repository.getProductVariants(productId).collectLatest { list ->
                _variants.value = list
            }
        }
    }

    fun selectVariant(variant: ProductVariant) {
        _selectedVariant.value = variant
    }

    private fun fetchShopDetails() {
        viewModelScope.launch {
            getShopDetailsUseCase(shopId).collectLatest { resource ->
                _shop.value = resource
            }
        }
    }

    fun placeOrderInDatabase(
        product: Product, 
        shop: Shop, 
        quantity: Int,
        variantId: String = "", // Required for E_COMMERCE products
        variantName: String = "", // Required for E_COMMERCE products
        variantPrice: Double = 0.0, // Required for E_COMMERCE products
        isPreOrder: Boolean = false,
        preOrderDate: Long = 0L,
        preOrderTime: String = "",
        preOrderNote: String = ""
    ) {
        viewModelScope.launch {
            _orderStatus.value = Resource.Loading
            
            // For E_COMMERCE products, variantId and variantPrice are required
            if (product.productModel == "E_COMMERCE" && (variantId.isEmpty() || variantPrice == 0.0)) {
                _orderStatus.value = Resource.Error("Please select a variant before placing order")
                return@launch
            }
            
            // Check if variant is available (for E_COMMERCE products)
            if (product.productModel == "E_COMMERCE" && variantId.isNotEmpty()) {
                val variants = _variants.value
                if (variants is Resource.Success) {
                    val variant = variants.data.find { it.variantId == variantId }
                    if (variant != null && !variant.isAvailable) {
                        _orderStatus.value = Resource.Error("This variant is not available")
                        return@launch
                    }
                }
            }
            
            val cartItem = CartItem(
                productId = product.productId,
                variantId = variantId, // For E_COMMERCE: variantId, for SERVICE: serviceId, for CLASSIFIED: empty
                shopId = product.shopId,
                productName = product.productName,
                variantName = variantName,
                productImage = product.productImage,
                price = variantPrice, // Price from variant/service, not product
                quantity = quantity,
                category = product.category // Include product category
            )
            val order = Order(
                shopId = shop.shopId,
                shopName = shop.shopName,
                items = listOf(cartItem),
                totalPrice = variantPrice * quantity,
                isPreOrder = isPreOrder,
                preOrderDate = preOrderDate,
                preOrderTime = preOrderTime,
                preOrderNote = preOrderNote
            )
            _orderStatus.value = placeOrderUseCase(order)
        }
    }

    fun addToCart(product: Product, quantity: Int, variantId: String = "", variantName: String = "", variantPrice: Double = 0.0) {
        viewModelScope.launch {
            _cartStatus.value = Resource.Loading
            
            // For E_COMMERCE products, variantId and variantPrice are required
            if (product.productModel == "E_COMMERCE" && (variantId.isEmpty() || variantPrice == 0.0)) {
                _cartStatus.value = Resource.Error("Please select a variant before adding to cart")
                return@launch
            }
            
            // Check if variant is available (for E_COMMERCE products)
            if (product.productModel == "E_COMMERCE" && variantId.isNotEmpty()) {
                val variants = _variants.value
                if (variants is Resource.Success) {
                    val variant = variants.data.find { it.variantId == variantId }
                    if (variant != null && !variant.isAvailable) {
                        _cartStatus.value = Resource.Error("This variant is not available")
                        return@launch
                    }
                }
            }
            
            // Use repository's addToCartWithVariant method
            val result = repository.addToCartWithVariant(
                productId = product.productId,
                variantId = variantId,
                shopId = product.shopId,
                productName = product.productName,
                variantName = variantName,
                productImage = product.productImage,
                price = variantPrice,
                quantity = quantity,
                category = product.category // Include product category
            )
            _cartStatus.value = result
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            _deleteStatus.value = Resource.Loading
            _deleteStatus.value = deleteProductUseCase(product)
        }
    }
}
