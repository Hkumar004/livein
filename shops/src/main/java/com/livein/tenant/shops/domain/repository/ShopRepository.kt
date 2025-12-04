package com.livein.tenant.shops.domain.repository

import android.net.Uri
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.ProductVariant
import com.livein.tenant.shops.data.model.ProductService
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.model.CartItem
import kotlinx.coroutines.flow.Flow

interface ShopRepository {

    // --- Shop Owner Methods ---

    /**
     * Creates a new shop in the database with "pending" status.
     * This includes uploading the shop image to Firebase Storage (optional).
     */
    suspend fun createShop(shop: Shop, imageUri: Uri?): Resource<Unit>

    /**
     * Updates an existing shop in the database.
     * This includes uploading a new shop image to Firebase Storage if provided.
     */
    suspend fun updateShop(shop: Shop, imageUri: Uri? = null): Resource<Unit>

    /**
     * Deletes a shop from the database (and its image from storage).
     * This will also delete all products and orders associated with the shop.
     */
    suspend fun deleteShop(shopId: String): Resource<Unit>

    // --- Shop Owner Product Management Methods ---

    /**
     * Gets a specific shop's details, owned by the currently logged-in user.
     * This will be used for the "My Shop" page.
     */
    fun getShopForOwner(ownerId: String): Flow<Resource<Shop>>

    /**
     * Gets all products for a specific shop.
     */
    fun getProductsForShop(shopId: String): Flow<Resource<List<Product>>>

    /**
     * Adds a new product to a shop.
     * If imageUri is provided, uploads the product image; otherwise creates product without image.
     */
    // Returns the created productId on success
    suspend fun addProduct(product: Product, imageUri: Uri?): Resource<String>

    /**
     * Updates an existing product.
     * If imageUri is not null, it uploads a new image.
     */
    suspend fun updateProduct(product: Product, imageUri: Uri?): Resource<Unit>

    /**
     * Deletes a product from a shop (and its image from storage).
     */
    suspend fun deleteProduct(product: Product): Resource<Unit>

    // --- Product Variant Methods (for E-commerce products) ---

    /**
     * Gets all variants for a specific product.
     */
    fun getProductVariants(productId: String): Flow<Resource<List<ProductVariant>>>

    /**
     * Adds a new variant to a product.
     */
    suspend fun addProductVariant(variant: ProductVariant): Resource<Unit>

    /**
     * Updates an existing product variant.
     */
    suspend fun updateProductVariant(variant: ProductVariant): Resource<Unit>

    /**
     * Deletes a product variant.
     */
    suspend fun deleteProductVariant(productId: String, variantId: String): Resource<Unit>

    // --- Product Service Methods (for Service products like Iron Clothes) ---

    /**
     * Gets all services for a specific shop.
     */
    fun getProductServices(shopId: String): Flow<Resource<List<ProductService>>>

    /**
     * Adds a new service to a shop.
     */
    suspend fun addProductService(service: ProductService): Resource<Unit>

    /**
     * Updates an existing product service.
     */
    suspend fun updateProductService(service: ProductService): Resource<Unit>

    /**
     * Deletes a product service.
     */
    suspend fun deleteProductService(shopId: String, serviceId: String): Resource<Unit>

    // --- Customer Browsing Methods ---

    /**
     * Gets a list of all *approved* shops for customers to browse.
     */
    fun getApprovedShops(): Flow<Resource<List<Shop>>>

    /**
     * Gets a list of all *approved* shops filtered by shop type (society_shop or city_shop).
     */
    fun getApprovedShopsByType(shopType: String): Flow<Resource<List<Shop>>>

    /**
     * Gets a list of all *approved* shops filtered by shop type and society ID.
     * For local shops (society_shop), only shops from the same society are returned.
     * For city shops (city_shop), societyId is ignored and all city shops are returned.
     */
    fun getApprovedShopsByTypeAndSociety(shopType: String, societyId: String): Flow<Resource<List<Shop>>>

    /**
     * Gets shops filtered by filterType ("Local" or "City") and catalogType.
     * For "Local": filters by catalogType_society_status = "${catalogType}_${societyId}_approved"
     * For "City": filters by catalogType_status = "${catalogType}_approved"
     */
    fun getShops(filterType: String, category: String): Flow<Resource<List<Shop>>>

    /**
     * Gets the public details for a single shop.
     */
    fun getShopDetails(shopId: String): Flow<Resource<Shop>>

    // --- Shopping Cart Methods ---

    /**
     * Adds a product to the user's shopping cart
     */
    suspend fun addToCart(product: Product, quantity: Int): Resource<Unit>

    /**
     * Gets the current user's shopping cart
     */
    fun getCart(): Flow<Resource<List<CartItem>>>

    /**
     * Updates the quantity of an item in the cart
     */
    suspend fun updateCartItemQuantity(productId: String, quantity: Int): Resource<Unit>

    /**
     * Removes an item from the cart
     */
    suspend fun removeFromCart(productId: String): Resource<Unit>

    /**
     * Clears the entire cart
     */
    suspend fun clearCart(): Resource<Unit>

    /**
     * Places an order from the cart
     * @param shopId The shop ID to place order from
     * @param isPreOrder Whether this is a pre-order
     * @param preOrderDate Scheduled date for pre-order (timestamp)
     * @param preOrderTime Scheduled time for pre-order (e.g., "14:30" or "Afternoon")
     * @param preOrderNote Additional notes for pre-order
     */
    suspend fun placeOrderFromCart(
        shopId: String,
        isPreOrder: Boolean = false,
        preOrderDate: Long = 0L,
        preOrderTime: String = "",
        preOrderNote: String = ""
    ): Resource<Unit>
    
    /**
     * Gets the details for a single, specific product.
     */
    fun getProductDetails(shopId: String, productId: String): Flow<Resource<Product>>

    // Note: We can REUSE the 'getProductsForShop(shopId: String)' method from Day 3.

    // --- Order Management Methods ---

    /**
     * Places a new order, writing to BOTH the shop's order list
     * AND the customer's personal order history.
     */
    suspend fun placeOrder(order: Order): Resource<Unit>

    /**
     * (FOR SHOP OWNER) Gets a list of all orders placed at their shop.
     */
    fun getOrdersForShop(shopId: String): Flow<Resource<List<Order>>>

    /**
     * (FOR CUSTOMER) Gets a list of all orders placed by this user.
     */
    fun getOrdersForCustomer(customerUserId: String): Flow<Resource<List<Order>>>

    /**
     * Updates the status of an order (with fan-out write to both locations).
     */
    suspend fun updateOrderStatus(order: Order, newStatus: String): Resource<Unit>

    // --- We will add more methods here on other days ---
}
