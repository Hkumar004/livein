package com.livein.tenant.shops.data.repository.impl

import android.net.Uri
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.FirebaseApp
import com.livein.tenant.core.utils.Resource
import com.livein.tenant.core.utils.SharedPrefManager
import com.livein.tenant.shops.data.model.Shop
import com.livein.tenant.shops.data.model.Product
import com.livein.tenant.shops.data.model.ProductVariant
import com.livein.tenant.shops.data.model.ProductService
import com.livein.tenant.shops.data.model.Order
import com.livein.tenant.shops.data.model.CartItem
import com.livein.tenant.shops.domain.repository.ShopRepository
import com.livein.tenant.shops.utils.OrderNotificationHelper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ShopRepositoryImpl : ShopRepository {
    
    private val dbRef = FirebaseDatabase.getInstance().reference
    // Resolve bucket from google-services.json at runtime to support both appspot.com and firebasestorage.app
    private val storageRef = run {
        val bucketFromOptions = try {
            FirebaseApp.getInstance().options.storageBucket
        } catch (e: Exception) {
            null
        }
        val gsUrl = when {
            !bucketFromOptions.isNullOrBlank() && bucketFromOptions.startsWith("gs://") -> bucketFromOptions
            !bucketFromOptions.isNullOrBlank() -> "gs://$bucketFromOptions"
            else -> null
        }
        if (gsUrl != null) {
            FirebaseStorage.getInstance(gsUrl).reference
        } else {
            // Fallback to default instance if options are unavailable
            FirebaseStorage.getInstance().reference
        }
    }
    private val auth = FirebaseAuth.getInstance()
    
    private val shopsRef = dbRef.child("shops")
    private val productsRef = dbRef.child("products")
    private val productVariantsRef = dbRef.child("product_variants")
    private val productServicesRef = dbRef.child("product_services")
    private val ordersRef = dbRef.child("orders")
    private val userOrdersRef = dbRef.child("user_orders")
    private val cartRef = dbRef.child("cart")
    
    override suspend fun createShop(shop: Shop, imageUri: Uri?): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) {
                Log.e("ShopRepositoryImpl", "User not logged in")
                return Resource.Error("User not logged in")
            }

            Log.d("ShopRepositoryImpl", "Creating shop for user: $uid")
            Log.d("ShopRepositoryImpl", "Shop data: $shop")

            // 1. Generate a unique ID for the new shop
            val shopId = shopsRef.push().key
            if (shopId == null) {
                Log.e("ShopRepositoryImpl", "Could not create shop ID")
                return Resource.Error("Could not create shop ID")
            }

            Log.d("ShopRepositoryImpl", "Generated shop ID: $shopId")

            // 2. Upload the image to Firebase Storage (optional)
            var downloadUrl = ""
            if (imageUri != null) {
                try {
                    val imageRef = storageRef.child("shop_images/$shopId.jpg")
                    Log.d("ShopRepositoryImpl", "Uploading image to: shop_images/$shopId.jpg")
                    
                    val uploadTask = imageRef.putFile(imageUri).await()
                    downloadUrl = uploadTask.storage.downloadUrl.await().toString()
                    
                    Log.d("ShopRepositoryImpl", "Image uploaded successfully. Download URL: $downloadUrl")
                } catch (e: Exception) {
                    Log.w("ShopRepositoryImpl", "Failed to upload image, continuing without image: ${e.message}")
                    // Continue without image - shop will be created with empty shopImage
                    downloadUrl = ""
                }
            } else {
                Log.d("ShopRepositoryImpl", "No image provided, creating shop without image")
            }

            // 3. Create final Shop object (approval strictly via status)
            val societyId = shop.societyId
            val status = "pending"
            val catalogType = shop.catalogType

            // 4. Create the final Shop object
            val newShop = shop.copy(
                shopId = shopId,
                ownerUserId = uid,
                shopImage = downloadUrl,
                status = status // Requires admin approval
            )

            Log.d("ShopRepositoryImpl", "Final shop object: $newShop")

            // 5. Save to Realtime Database
            shopsRef.child(shopId).setValue(newShop).await()
            Log.d("ShopRepositoryImpl", "Shop saved to database successfully")
            
            Resource.Success(Unit)
        } catch (e: Exception) {
            Log.e("ShopRepositoryImpl", "Error creating shop", e)
            Resource.Error(e.message ?: "Failed to create shop")
        }
    }

    override suspend fun updateShop(shop: Shop, imageUri: Uri?): Resource<Unit> {
        return try {
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser == null) {
                return Resource.Error("User not logged in")
            }

            val uid = currentUser.uid

            // Verify ownership
            val shopRef = shopsRef.child(shop.shopId)
            val snapshot = shopRef.get().await()
            val existingShop = snapshot.getValue(Shop::class.java)
            
            if (existingShop?.ownerUserId != uid) {
                return Resource.Error("You can only update your own shop")
            }

            var downloadUrl = shop.shopImage // Keep existing image if no new one provided

            // Upload new image if provided
            if (imageUri != null) {
                val imageRef = storageRef.child("shop_images/${shop.shopId}_${System.currentTimeMillis()}")
                val uploadTask = imageRef.putFile(imageUri)
                val snapshot = uploadTask.await()
                downloadUrl = snapshot.storage.downloadUrl.await().toString()
            }

            // Update shop data (approval controlled only by status)
            val updatedShop = if (shop.status != existingShop?.status) {
                shop.copy(
                    shopImage = downloadUrl
                )
            } else {
                shop.copy(shopImage = downloadUrl)
            }
            
            shopRef.setValue(updatedShop).await()

            Log.d("ShopRepository", "Shop updated successfully: ${shop.shopId}")
            Resource.Success(Unit)

        } catch (e: Exception) {
            Log.e("ShopRepository", "Error updating shop", e)
            Resource.Error("Failed to update shop: ${e.message}")
        }
    }

    override suspend fun deleteShop(shopId: String): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership before deleting
            val shopRef = shopsRef.child(shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only delete your own shop")
            }

            // 1. Delete all products for this shop (from database)
            productsRef.child(shopId).removeValue().await()

            // 2. Delete all product images for this shop (from storage)
            try {
                val productImagesRef = storageRef.child("product_images/$shopId")
                val listResult = productImagesRef.listAll().await()
                listResult.items.forEach { item ->
                    item.delete().await()
                }
            } catch (e: Exception) {
                Log.w("ShopRepositoryImpl", "Failed to delete product images: ${e.message}")
                // Continue with deletion even if image deletion fails
            }

            // 3. Delete all orders for this shop (from orders/$shopId)
            ordersRef.child(shopId).removeValue().await()

            // 4. Delete the shop image from storage
            try {
                val shopImageRef = storageRef.child("shop_images/$shopId.jpg")
                shopImageRef.delete().await()
            } catch (e: Exception) {
                Log.w("ShopRepositoryImpl", "Failed to delete shop image: ${e.message}")
                // Continue with deletion even if image deletion fails
            }

            // 5. Finally, delete the shop from database
            shopRef.removeValue().await()

            Log.d("ShopRepository", "Shop deleted successfully: $shopId")
            Resource.Success(Unit)

        } catch (e: Exception) {
            Log.e("ShopRepository", "Error deleting shop", e)
            Resource.Error("Failed to delete shop: ${e.message}")
        }
    }

    // --- Shop Owner Product Management Methods ---

    override fun getShopForOwner(ownerId: String): Flow<Resource<Shop>> = callbackFlow {
        trySend(Resource.Loading)
        
        val query = shopsRef.orderByChild("ownerUserId").equalTo(ownerId).limitToFirst(1)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shopSnapshot = snapshot.children.firstOrNull()
                if (shopSnapshot != null) {
                    val shopId = shopSnapshot.key ?: ""
                    val shop = shopSnapshot.getValue(Shop::class.java)
                    shop?.let { 
                        trySend(Resource.Success(it.copy(shopId = shopId)))
                    } ?: trySend(Resource.Error("No shop found for this owner."))
                } else {
                    trySend(Resource.Error("No shop found for this owner."))
                }
            }
            
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getProductsForShop(shopId: String): Flow<Resource<List<Product>>> = callbackFlow {
        trySend(Resource.Loading)
        
        val query = productsRef.child(shopId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val products = mutableListOf<Product>()
                snapshot.children.forEach { productSnapshot ->
                    val productId = productSnapshot.key ?: return@forEach
                    val product = productSnapshot.getValue(Product::class.java)
                    product?.let { products.add(it.copy(productId = productId)) }
                }
                trySend(Resource.Success(products))
            }
            
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override suspend fun addProduct(product: Product, imageUri: Uri?): Resource<String> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            val shopId = product.shopId
            if (shopId.isEmpty()) return Resource.Error("Shop ID is missing")

            // Verify ownership and approval status before adding product
            val shopRef = shopsRef.child(shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only add products to your own shop")
            }
            
            if (shop.status != "approved") {
                return Resource.Error("Your shop must be approved before you can add products")
            }

            // 1. Generate new Product ID
            val productId = productsRef.child(shopId).push().key ?: return Resource.Error("Could not create product ID")

            // 2. Upload Image (OPTIONAL)
            var downloadUrl = ""
            if (imageUri != null) {
                val imageRef = storageRef.child("product_images/$shopId/$productId.jpg")
                downloadUrl = imageRef.putFile(imageUri).await().storage.downloadUrl.await().toString()
            }

            // 3. Create final Product object
            val newProduct = product.copy(
                productId = productId,
                productImage = downloadUrl
            )

            // 4. Save to RTDB
            productsRef.child(shopId).child(productId).setValue(newProduct).await()
            Resource.Success(productId)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to add product")
        }
    }

    override suspend fun updateProduct(product: Product, imageUri: Uri?): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            val shopId = product.shopId
            val productId = product.productId
            if (shopId.isEmpty() || productId.isEmpty()) return Resource.Error("Invalid product data")

            // Verify ownership and approval status before updating product
            val shopRef = shopsRef.child(shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only update products in your own shop")
            }
            
            if (shop.status != "approved") {
                return Resource.Error("Your shop must be approved before you can update products")
            }

            var finalProduct = product

            // 1. If a new image is provided, upload it and update the URL
            if (imageUri != null) {
                val imageRef = storageRef.child("product_images/$shopId/$productId.jpg")
                val downloadUrl = imageRef.putFile(imageUri).await().storage.downloadUrl.await().toString()
                finalProduct = product.copy(productImage = downloadUrl)
            }

            // 2. Save updated product to RTDB
            productsRef.child(shopId).child(productId).setValue(finalProduct).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update product")
        }
    }

    override suspend fun deleteProduct(product: Product): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            val shopId = product.shopId
            val productId = product.productId
            if (shopId.isEmpty() || productId.isEmpty()) return Resource.Error("Invalid product data")

            // Verify ownership before deleting product
            val shopRef = shopsRef.child(shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only delete products from your own shop")
            }

            // 1. Delete from RTDB
            productsRef.child(shopId).child(productId).removeValue().await()

            // 2. Delete image from Storage
            val imageRef = storageRef.child("product_images/$shopId/$productId.jpg")
            imageRef.delete().await()
            
            Resource.Success(Unit)
        } catch (e: Exception) {
            // Don't fail if image deletion fails (it might not exist)
            if (e is com.google.firebase.storage.StorageException && e.errorCode == com.google.firebase.storage.StorageException.ERROR_OBJECT_NOT_FOUND) {
                 Resource.Success(Unit) // Still a success if DB entry was removed
            } else {
                 Resource.Error(e.message ?: "Failed to delete product")
            }
        }
    }

    // --- Customer Browsing Methods ---

    override fun getApprovedShops(): Flow<Resource<List<Shop>>> = callbackFlow {
        trySend(Resource.Loading)

        val query = shopsRef.orderByChild("status").equalTo("approved")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shops = mutableListOf<Shop>()
                snapshot.children.forEach { shopSnapshot ->
                    val shopId = shopSnapshot.key ?: return@forEach
                    val shop = shopSnapshot.getValue(Shop::class.java)
                    shop?.let { shops.add(it.copy(shopId = shopId)) }
                }
                trySend(Resource.Success(shops))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getApprovedShopsByType(shopType: String): Flow<Resource<List<Shop>>> = callbackFlow {
        trySend(Resource.Loading)

        val query = shopsRef.orderByChild("status").equalTo("approved")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shops = mutableListOf<Shop>()
                snapshot.children.forEach { shopSnapshot ->
                    val shopId = shopSnapshot.key ?: return@forEach
                    val shop = shopSnapshot.getValue(Shop::class.java)
                    // Filter by shopType
                    shop?.let {
                        if (it.shopType == shopType) {
                            shops.add(it.copy(shopId = shopId))
                        }
                    }
                }
                trySend(Resource.Success(shops))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getApprovedShopsByTypeAndSociety(shopType: String, societyId: String): Flow<Resource<List<Shop>>> = callbackFlow {
        trySend(Resource.Loading)

        val query = shopsRef.orderByChild("status").equalTo("approved")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shops = mutableListOf<Shop>()
                snapshot.children.forEach { shopSnapshot ->
                    val shopId = shopSnapshot.key ?: return@forEach
                    val shop = shopSnapshot.getValue(Shop::class.java)
                    shop?.let {
                        // Filter by shopType first
                        if (it.shopType == shopType) {
                            // For local shops (society_shop), filter by societyId
                            // For city shops (city_shop), show all regardless of societyId
                            if (shopType == "society_shop") {
                                if (it.societyId == societyId && !societyId.isEmpty()) {
                                    shops.add(it.copy(shopId = shopId))
                                }
                            } else if (shopType == "city_shop") {
                                // City shops are available to everyone, no society filtering
                                shops.add(it.copy(shopId = shopId))
                            }
                        }
                    }
                }
                trySend(Resource.Success(shops))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getShops(filterType: String, category: String): Flow<Resource<List<Shop>>> = callbackFlow {
        trySend(Resource.Loading)
        
        val query = when (filterType) {
            "Local" -> {
                // For Local shops: query by status (approved), then filter by category, shopType, and societyId
                val societyId = SharedPrefManager.getString("societyId", "")
                if (societyId.isEmpty()) {
                    // No society ID - return empty result
                    Log.d("ShopRepositoryImpl", "getShops: No society ID for Local shops")
                    trySend(Resource.Success(emptyList()))
                    close()
                    return@callbackFlow
                }
                Log.d("ShopRepositoryImpl", "getShops Local: category=$category, societyId=$societyId")
                // Simple query by status - no need to check composite keys
                shopsRef.orderByChild("status").equalTo("approved")
            }
            "City" -> {
                // For City shops: query by status (approved), then filter by category and shopType
                Log.d("ShopRepositoryImpl", "getShops City: category=$category")
                // Simple query by status - no need to check composite keys
                shopsRef.orderByChild("status").equalTo("approved")
            }
            else -> {
                // Fallback: query all approved shops
                Log.d("ShopRepositoryImpl", "getShops: Fallback query for all approved shops")
                shopsRef.orderByChild("status").equalTo("approved")
            }
        }
        
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shops = mutableListOf<Shop>()
                val totalShops = snapshot.childrenCount
                Log.d("ShopRepositoryImpl", "getShops onDataChange: Found $totalShops shops in snapshot")
                
                snapshot.children.forEach { shopSnapshot ->
                    val shopId = shopSnapshot.key ?: return@forEach
                    val shop = shopSnapshot.getValue(Shop::class.java)
                    shop?.let {
                        // Read category field directly from snapshot for backward compatibility
                        val oldCategory = shopSnapshot.child("category").getValue(String::class.java) ?: ""
                        val shopCategory = if (it.catalogType.isNotEmpty()) it.catalogType else oldCategory
                        
                        Log.d("ShopRepositoryImpl", "getShops: Processing shop $shopId - status=${it.status}, shopType=${it.shopType}, catalogType=${it.catalogType}, oldCategory=$oldCategory, using=$shopCategory")
                        
                        // Only include approved shops - no need to check composite keys
                        // If status is approved and matches catalogType/category AND shopType, include it
                        if (it.status.equals("approved", ignoreCase = true)) {
                            val shouldInclude = when (filterType) {
                                "Local" -> {
                                    // For Local: must be society_shop AND match catalogType/category AND match societyId
                                    val societyId = SharedPrefManager.getString("societyId", "")
                                    it.shopType == "society_shop" && 
                                    it.societyId == societyId &&
                                    shopCategory.equals(category, ignoreCase = true)
                                }
                                "City" -> {
                                    // For City: must be city_shop AND match catalogType/category
                                    it.shopType == "city_shop" && 
                                    shopCategory.equals(category, ignoreCase = true)
                                }
                                else -> true
                            }
                            if (shouldInclude) {
                                shops.add(it.copy(shopId = shopId))
                                Log.d("ShopRepositoryImpl", "getShops: Added shop $shopId to results")
                            } else {
                                Log.d("ShopRepositoryImpl", "getShops: Shop $shopId excluded - shopType=${it.shopType}, shopCategory=$shopCategory, expected category=$category")
                            }
                        } else {
                            Log.d("ShopRepositoryImpl", "getShops: Shop $shopId excluded - status is ${it.status}, not approved")
                        }
                    }
                }
                Log.d("ShopRepositoryImpl", "getShops: Returning ${shops.size} shops")
                trySend(Resource.Success(shops))
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("ShopRepositoryImpl", "getShops onCancelled: ${error.message}")
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getShopDetails(shopId: String): Flow<Resource<Shop>> = callbackFlow {
        trySend(Resource.Loading)

        val query = shopsRef.child(shopId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val shop = snapshot.getValue(Shop::class.java)
                if (shop != null && shop.status == "approved") {
                    trySend(Resource.Success(shop.copy(shopId = shopId)))
                } else if (shop == null) {
                    trySend(Resource.Error("Shop not found."))
                } else {
                    trySend(Resource.Error("This shop is not currently available."))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getProductDetails(shopId: String, productId: String): Flow<Resource<Product>> = callbackFlow {
        trySend(Resource.Loading)

        val query = productsRef.child(shopId).child(productId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val product = snapshot.getValue(Product::class.java)
                if (product != null) {
                    trySend(Resource.Success(product.copy(productId = productId)))
                } else {
                    trySend(Resource.Error("Product not found."))
                }
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    // --- Order Management Methods ---

    /**
     * Helper function to get user details from SharedPrefManager and Firebase
     */
    private fun getUserDetails(): Pair<String, Map<String, String>> {
        val email = auth.currentUser?.email ?: ""
        val userName = SharedPrefManager.getString("userName", "")
        val contactNo = SharedPrefManager.getString("contactNo", "")
        val societyId = SharedPrefManager.getString("societyId", "")
        val societyName = SharedPrefManager.getString("societyName", "")
        val flatDetails = SharedPrefManager.getString("flatDetails", "")
        
        return email to mapOf(
            "customerName" to userName,
            "customerContact" to contactNo,
            "customerEmail" to email,
            "customerSocietyId" to societyId,
            "customerSocietyName" to societyName,
            "customerFlatDetails" to flatDetails
        )
    }

    override suspend fun placeOrder(order: Order): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            val shopId = order.shopId
            if (shopId.isEmpty()) return Resource.Error("Shop ID is missing")

            // Get user details
            val (userEmail, userDetails) = getUserDetails()
            
            // Get shop details to include shop name
            val shopSnapshot = shopsRef.child(shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            val shopName = shop?.shopName ?: ""

            // 1. Generate a unique ID for the new order
            val orderId = ordersRef.child(shopId).push().key ?: return Resource.Error("Could not create order ID")

            // 2. Create the final Order object with all user details and preserve pre-order fields
            val newOrder = order.copy(
                orderId = orderId,
                shopId = shopId,
                shopName = shopName,
                customerUserId = uid,
                customerName = userDetails["customerName"] ?: "",
                customerContact = userDetails["customerContact"] ?: "",
                customerEmail = userEmail,
                customerSocietyId = userDetails["customerSocietyId"] ?: "",
                customerSocietyName = userDetails["customerSocietyName"] ?: "",
                customerFlatDetails = userDetails["customerFlatDetails"] ?: "",
                orderStatus = "placed",
                timestamp = System.currentTimeMillis(),
                // Explicitly preserve pre-order fields
                isPreOrder = order.isPreOrder,
                preOrderDate = order.preOrderDate,
                preOrderTime = order.preOrderTime,
                preOrderNote = order.preOrderNote
            )

            // 3. Create a multi-path fan-out update
            val updateMap = mapOf(
                "orders/$shopId/$orderId" to newOrder,
                "user_orders/$uid/$orderId" to newOrder
            )

            // 4. Atomically write to both locations
            dbRef.updateChildren(updateMap).await()
            
            // Log pre-order status for debugging
            if (newOrder.isPreOrder) {
                Log.d("ShopRepositoryImpl", "Pre-order placed: orderId=${newOrder.orderId}, shopId=$shopId, isPreOrder=${newOrder.isPreOrder}, date=${newOrder.preOrderDate}, time=${newOrder.preOrderTime}")
            }
            
            // 5. Send notification to shop owner about new order
            shop?.let {
                try {
                    OrderNotificationHelper.notifyShopOwnerNewOrder(newOrder, it)
                } catch (e: Exception) {
                    Log.e("ShopRepositoryImpl", "Failed to send notification to shop owner", e)
                    // Don't fail the order placement if notification fails
                }
            }
            
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to place order")
        }
    }

    override fun getOrdersForShop(shopId: String): Flow<Resource<List<Order>>> = callbackFlow {
        trySend(Resource.Loading)

        // Order by timestamp to get them in chronological order
        val query = ordersRef.child(shopId).orderByChild("timestamp")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val orders = mutableListOf<Order>()
                val failedOrders = mutableListOf<String>()
                
                snapshot.children.forEach { orderSnapshot ->
                    try {
                        // Try to get order data
                        val orderData = orderSnapshot.getValue(Order::class.java)
                        if (orderData != null) {
                            // Check if preOrder field exists in snapshot (handles both "preOrder" and "isPreOrder")
                            val preOrderValue = orderSnapshot.child("preOrder").getValue(Boolean::class.java) 
                                ?: orderSnapshot.child("isPreOrder").getValue(Boolean::class.java)
                                ?: false
                            
                            // Ensure orderId is set from snapshot key if missing
                            val orderId = orderSnapshot.key ?: ""
                            val orderWithId = if (orderData.orderId.isEmpty()) {
                                orderData.copy(orderId = orderId)
                            } else {
                                orderData
                            }
                            // Manually set isPreOrder from database value (handles PropertyName mapping issue)
                            orderWithId.isPreOrder = preOrderValue
                            orders.add(orderWithId)
                            
                            // Log pre-order status for debugging
                            if (orderWithId.isPreOrder) {
                                Log.d("ShopRepositoryImpl", "Found pre-order: ${orderWithId.orderId}, isPreOrder=${orderWithId.isPreOrder}, date=${orderWithId.preOrderDate}, time=${orderWithId.preOrderTime}")
                            }
                            
                            // Log all orders for debugging
                            Log.d("ShopRepositoryImpl", "Order loaded: ${orderWithId.orderId}, status=${orderWithId.orderStatus}, preOrder=${orderWithId.isPreOrder}, customer=${orderWithId.customerName}")
                        } else {
                            failedOrders.add(orderSnapshot.key ?: "unknown")
                            Log.e("ShopRepositoryImpl", "Failed to deserialize order: ${orderSnapshot.key}, data: ${orderSnapshot.value}")
                        }
                    } catch (e: Exception) {
                        failedOrders.add(orderSnapshot.key ?: "unknown")
                        Log.e("ShopRepositoryImpl", "Error deserializing order ${orderSnapshot.key}: ${e.message}", e)
                    }
                }
                
                // Reverse the list to show newest orders first in the UI
                val preOrderCount = orders.count { it.isPreOrder }
                Log.d("ShopRepositoryImpl", "Shop $shopId - Total orders loaded: ${orders.size}, Pre-orders: $preOrderCount, Failed: ${failedOrders.size}")
                if (failedOrders.isNotEmpty()) {
                    Log.w("ShopRepositoryImpl", "Failed to load orders: $failedOrders")
                }
                
                trySend(Resource.Success(orders.asReversed()))
            }
            override fun onCancelled(error: DatabaseError) {
                Log.e("ShopRepositoryImpl", "Error loading orders for shop $shopId: ${error.message}")
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override fun getOrdersForCustomer(customerUserId: String): Flow<Resource<List<Order>>> = callbackFlow {
        trySend(Resource.Loading)

        val query = userOrdersRef.child(customerUserId).orderByChild("timestamp")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val orders = snapshot.children.mapNotNull { it.getValue(Order::class.java) }
                trySend(Resource.Success(orders.asReversed()))
            }
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    // --- Shopping Cart Methods ---

    override suspend fun addToCart(product: Product, quantity: Int): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            // Check if user is not the shop owner
            val shopRef = shopsRef.child(product.shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId == uid) {
                return Resource.Error("You cannot add your own products to cart")
            }

            // NOTE: This method signature is deprecated - should use addToCartWithVariant instead
            // For E_COMMERCE products, variant selection is required
            if (product.productModel == "E_COMMERCE") {
                return Resource.Error("Please select a variant before adding to cart. Use addToCartWithVariant method.")
            }

            // For CLASSIFIED and SERVICE products, create cart item without variant
            val cartItem = CartItem(
                productId = product.productId,
                variantId = "", // No variant for CLASSIFIED/SERVICE in this legacy method
                shopId = product.shopId,
                productName = product.productName,
                variantName = "",
                productImage = product.productImage,
                price = 0.0, // Price must be set from variant/service, not product
                quantity = quantity,
                category = product.category
            )

            // Use productId as key, but for variants we should use variantId
            cartRef.child(uid).child(product.productId).setValue(cartItem).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to add to cart")
        }
    }
    
    // New method for adding to cart with variant support
    suspend fun addToCartWithVariant(
        productId: String,
        variantId: String,
        shopId: String,
        productName: String,
        variantName: String,
        productImage: String,
        price: Double,
        quantity: Int,
        category: String = "" // Optional product category
    ): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            // Check if user is not the shop owner
            val shopRef = shopsRef.child(shopId)
            val snapshot = shopRef.get().await()
            val shop = snapshot.getValue(Shop::class.java)
            
            if (shop?.ownerUserId == uid) {
                return Resource.Error("You cannot add your own products to cart")
            }

            // Check if variant is available
            if (variantId.isNotEmpty()) {
                val variantRef = productVariantsRef.child(productId).child(variantId)
                val variantSnapshot = variantRef.get().await()
                val variant = variantSnapshot.getValue(ProductVariant::class.java)
                if (variant == null) {
                    return Resource.Error("Variant not found")
                }
                if (!variant.isAvailable) {
                    return Resource.Error("This variant is not available")
                }
            }

            val cartItem = CartItem(
                productId = productId,
                variantId = variantId,
                shopId = shopId,
                productName = productName,
                variantName = variantName,
                productImage = productImage,
                price = price,
                quantity = quantity,
                category = category
            )

            // Use variantId as key to allow multiple variants of same product in cart
            val cartKey = if (variantId.isNotEmpty()) variantId else productId
            cartRef.child(uid).child(cartKey).setValue(cartItem).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to add to cart")
        }
    }

    override fun getCart(): Flow<Resource<List<CartItem>>> = callbackFlow {
        trySend(Resource.Loading)
        
        val uid = auth.currentUser?.uid
        if (uid == null) {
            trySend(Resource.Error("User not logged in"))
            close()
            return@callbackFlow
        }

        val query = cartRef.child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Safely parse cart items, skipping invalid entries (e.g., Long timestamps, metadata)
                val cartItems = snapshot.children.mapNotNull { childSnapshot ->
                    try {
                        childSnapshot.getValue(CartItem::class.java)
                    } catch (e: Exception) {
                        // Skip invalid entries (e.g., timestamps, metadata, corrupted data)
                        android.util.Log.w("ShopRepositoryImpl", "Skipping invalid cart entry: ${childSnapshot.key}, error: ${e.message}")
                        null
                    }
                }
                
                // Fetch product images for cart items that don't have them
                val updatedCartItems = cartItems.map { cartItem ->
                    if (cartItem.productImage.isEmpty()) {
                        // Try to fetch product image asynchronously
                        // For now, return cart item as-is - we'll update it in placeOrderFromCart
                        cartItem
                    } else {
                        cartItem
                    }
                }
                
                trySend(Resource.Success(updatedCartItems))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override suspend fun updateCartItemQuantity(productId: String, quantity: Int): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            if (quantity <= 0) {
                // Remove item if quantity is 0 or negative
                return removeFromCart(productId)
            }

            cartRef.child(uid).child(productId).child("quantity").setValue(quantity).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update cart item")
        }
    }

    override suspend fun removeFromCart(productId: String): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            cartRef.child(uid).child(productId).removeValue().await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to remove from cart")
        }
    }

    override suspend fun clearCart(): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            cartRef.child(uid).removeValue().await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to clear cart")
        }
    }

    override suspend fun placeOrderFromCart(shopId: String, isPreOrder: Boolean, preOrderDate: Long, preOrderTime: String, preOrderNote: String): Resource<Unit> {
        return try {
            val uid = auth.currentUser?.uid
            if (uid == null) return Resource.Error("User not logged in")

            // Get cart items
            val cartSnapshot = cartRef.child(uid).get().await()
            // Safely parse cart items, skipping invalid entries (e.g., Long timestamps, metadata)
            val cartItems = cartSnapshot.children.mapNotNull { childSnapshot ->
                try {
                    childSnapshot.getValue(CartItem::class.java)
                } catch (e: Exception) {
                    // Skip invalid entries (e.g., timestamps, metadata, corrupted data)
                    android.util.Log.w("ShopRepositoryImpl", "Skipping invalid cart entry in placeOrderFromCart: ${childSnapshot.key}, error: ${e.message}")
                    null
                }
            }
            
            if (cartItems.isEmpty()) {
                return Resource.Error("Cart is empty")
            }

            // Filter cart items for the specific shop
            var shopCartItems = cartItems.filter { it.shopId == shopId }

            if (shopCartItems.isEmpty()) {
                return Resource.Error("No items from this shop in cart")
            }

            // Fetch product images, category, and validate variant availability
            val updatedCartItems = mutableListOf<CartItem>()
            val unavailableItems = mutableListOf<String>()
            
            for (cartItem in shopCartItems) {
                // For E_COMMERCE products with variants, check availability
                if (cartItem.variantId.isNotEmpty()) {
                    try {
                        val variantSnapshot = productVariantsRef.child(cartItem.productId).child(cartItem.variantId).get().await()
                        val variant = variantSnapshot.getValue(ProductVariant::class.java)
                        if (variant == null || !variant.isAvailable) {
                            unavailableItems.add("${cartItem.productName} - ${cartItem.variantName}")
                            continue // Skip unavailable variant
                        }
                        // Variant is available, update price from variant
                        var updatedItem = cartItem.copy(price = variant.price)
                        
                        // Fetch product details if needed for image/category
                        if (updatedItem.productImage.isEmpty() || updatedItem.category.isEmpty()) {
                            try {
                                val productSnapshot = productsRef.child(shopId).child(cartItem.productId).get().await()
                                val product = productSnapshot.getValue(Product::class.java)
                                updatedItem = updatedItem.copy(
                                    productImage = product?.productImage ?: updatedItem.productImage,
                                    category = product?.category ?: updatedItem.category
                                )
                                
                                // Update cart item in database
                                if (product != null) {
                                    if (product.productImage.isNotEmpty()) {
                                        cartRef.child(uid).child(cartItem.variantId).child("productImage").setValue(product.productImage).await()
                                    }
                                    if (product.category.isNotEmpty()) {
                                        cartRef.child(uid).child(cartItem.variantId).child("category").setValue(product.category).await()
                                    }
                                }
                            } catch (e: Exception) {
                                // Continue with item even if product fetch fails
                            }
                        }
                        updatedCartItems.add(updatedItem)
                    } catch (e: Exception) {
                        // If variant fetch fails, skip item to be safe
                        unavailableItems.add("${cartItem.productName} - ${cartItem.variantName}")
                    }
                } else {
                    // Non-variant items (SERVICE, CLASSIFIED) - fetch product details if needed
                    var updatedItem = cartItem
                    if (cartItem.productImage.isEmpty() || cartItem.category.isEmpty()) {
                        try {
                            val productSnapshot = productsRef.child(shopId).child(cartItem.productId).get().await()
                            val product = productSnapshot.getValue(Product::class.java)
                            updatedItem = updatedItem.copy(
                                productImage = product?.productImage ?: cartItem.productImage,
                                category = product?.category ?: cartItem.category
                            )
                            
                            // Update cart item in database
                            if (product != null) {
                                if (product.productImage.isNotEmpty()) {
                                    cartRef.child(uid).child(cartItem.productId).child("productImage").setValue(product.productImage).await()
                                }
                                if (product.category.isNotEmpty()) {
                                    cartRef.child(uid).child(cartItem.productId).child("category").setValue(product.category).await()
                                }
                            }
                        } catch (e: Exception) {
                            // Continue with item even if product fetch fails
                        }
                    }
                    updatedCartItems.add(updatedItem)
                }
            }
            
            // If there are unavailable items, return error
            if (unavailableItems.isNotEmpty()) {
                return Resource.Error("Some items are no longer available:\n${unavailableItems.joinToString("\n")}\n\nPlease remove them from cart and try again.")
            }
            
            // If no items remain after filtering, return error
            if (updatedCartItems.isEmpty()) {
                return Resource.Error("No available items in cart for this shop")
            }
            
            shopCartItems = updatedCartItems

            // Get user details
            val (userEmail, userDetails) = getUserDetails()
            
            // Get shop details to include shop name
            val shopSnapshot = shopsRef.child(shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            val shopName = shop?.shopName ?: ""

            val totalPrice = shopCartItems.sumOf { it.price * it.quantity }
            val order = Order(
                shopId = shopId,
                shopName = shopName,
                items = shopCartItems,
                totalPrice = totalPrice,
                customerName = userDetails["customerName"] ?: "",
                customerContact = userDetails["customerContact"] ?: "",
                customerEmail = userEmail,
                customerSocietyId = userDetails["customerSocietyId"] ?: "",
                customerSocietyName = userDetails["customerSocietyName"] ?: "",
                customerFlatDetails = userDetails["customerFlatDetails"] ?: "",
                isPreOrder = isPreOrder,
                preOrderDate = preOrderDate,
                preOrderTime = preOrderTime,
                preOrderNote = preOrderNote
            )

            // Place the order with fan-out write
            val orderId = ordersRef.child(shopId).push().key ?: return Resource.Error("Could not create order ID")
            val newOrder = order.copy(
                orderId = orderId,
                customerUserId = uid,
                orderStatus = "placed",
                timestamp = System.currentTimeMillis(),
                // Explicitly preserve pre-order fields
                isPreOrder = order.isPreOrder,
                preOrderDate = order.preOrderDate,
                preOrderTime = order.preOrderTime,
                preOrderNote = order.preOrderNote
            )
            
            // Log pre-order status for debugging
            if (newOrder.isPreOrder) {
                Log.d("ShopRepositoryImpl", "Pre-order from cart placed: orderId=${newOrder.orderId}, shopId=$shopId, isPreOrder=${newOrder.isPreOrder}, date=${newOrder.preOrderDate}, time=${newOrder.preOrderTime}")
            }

            // Create multi-path fan-out update (same as placeOrder method)
            val updateMap = mapOf(
                "orders/$shopId/$orderId" to newOrder,
                "user_orders/$uid/$orderId" to newOrder
            )

            // Atomically write to both locations
            dbRef.updateChildren(updateMap).await()

            // Remove ordered items from cart - do this atomically for all items
            val cartRemovalTasks = shopCartItems.map { item ->
                cartRef.child(uid).child(item.productId).removeValue()
            }
            // Wait for all removals to complete
            cartRemovalTasks.forEach { it.await() }

            // Send notification to shop owner about new order
            shop?.let {
                try {
                    OrderNotificationHelper.notifyShopOwnerNewOrder(newOrder, it)
                } catch (e: Exception) {
                    Log.e("ShopRepositoryImpl", "Failed to send notification to shop owner", e)
                    // Don't fail the order placement if notification fails
                }
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to place order from cart")
        }
    }

    override suspend fun updateOrderStatus(order: Order, newStatus: String): Resource<Unit> {
        return try {
            val updatedOrder = order.copy(orderStatus = newStatus)
            val updateMap = mapOf(
                "orders/${order.shopId}/${order.orderId}" to updatedOrder,
                "user_orders/${order.customerUserId}/${order.orderId}" to updatedOrder
            )
            dbRef.updateChildren(updateMap).await()
            
            // Send notification to customer based on status
            try {
                when (newStatus.lowercase()) {
                    "completed" -> {
                        OrderNotificationHelper.notifyCustomerOrderCompleted(updatedOrder)
                    }
                    "cancelled" -> {
                        OrderNotificationHelper.notifyCustomerOrderCancelled(updatedOrder)
                    }
                    // For other statuses, you can add more notification types if needed
                }
            } catch (e: Exception) {
                Log.e("ShopRepositoryImpl", "Failed to send notification to customer", e)
                // Don't fail the status update if notification fails
            }
            
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update order status")
        }
    }

    // --- Product Variant Methods Implementation ---

    override fun getProductVariants(productId: String): Flow<Resource<List<ProductVariant>>> = callbackFlow {
        trySend(Resource.Loading)
        
        val query = productVariantsRef.child(productId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val variants = mutableListOf<ProductVariant>()
                snapshot.children.forEach { variantSnapshot ->
                    val variantId = variantSnapshot.key ?: return@forEach
                    val variant = variantSnapshot.getValue(ProductVariant::class.java)
                    variant?.let {
                        // Ensure isAvailable is read correctly, default to true if missing (backward compatibility)
                        val isAvailable = variantSnapshot.child("isAvailable").getValue(Boolean::class.java) ?: true
                        variants.add(it.copy(variantId = variantId, isAvailable = isAvailable))
                    }
                }
                trySend(Resource.Success(variants))
            }
            
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override suspend fun addProductVariant(variant: ProductVariant): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership through product
            val productSnapshot = productsRef.child(variant.shopId).child(variant.productId).get().await()
            val product = productSnapshot.getValue(Product::class.java)
            if (product == null) return Resource.Error("Product not found")

            val shopSnapshot = shopsRef.child(variant.shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only add variants to your own products")
            }

            val variantId = productVariantsRef.child(variant.productId).push().key
                ?: return Resource.Error("Could not create variant ID")

            val newVariant = variant.copy(variantId = variantId)
            productVariantsRef.child(variant.productId).child(variantId).setValue(newVariant).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to add product variant")
        }
    }

    override suspend fun updateProductVariant(variant: ProductVariant): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership
            val shopSnapshot = shopsRef.child(variant.shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only update variants in your own shop")
            }

            productVariantsRef.child(variant.productId).child(variant.variantId).setValue(variant).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update product variant")
        }
    }

    override suspend fun deleteProductVariant(productId: String, variantId: String): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Get variant to verify ownership
            val variantSnapshot = productVariantsRef.child(productId).child(variantId).get().await()
            val variant = variantSnapshot.getValue(ProductVariant::class.java)
            if (variant == null) return Resource.Error("Variant not found")

            val shopSnapshot = shopsRef.child(variant.shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only delete variants from your own shop")
            }

            productVariantsRef.child(productId).child(variantId).removeValue().await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to delete product variant")
        }
    }

    // --- Product Service Methods Implementation ---

    override fun getProductServices(shopId: String): Flow<Resource<List<ProductService>>> = callbackFlow {
        trySend(Resource.Loading)
        
        val query = productServicesRef.child(shopId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val services = mutableListOf<ProductService>()
                snapshot.children.forEach { serviceSnapshot ->
                    val serviceId = serviceSnapshot.key ?: return@forEach
                    val service = serviceSnapshot.getValue(ProductService::class.java)
                    service?.let { services.add(it.copy(serviceId = serviceId)) }
                }
                trySend(Resource.Success(services))
            }
            
            override fun onCancelled(error: DatabaseError) {
                trySend(Resource.Error(error.message, error.toException()))
                close()
            }
        }
        query.addValueEventListener(listener)
        awaitClose { query.removeEventListener(listener) }
    }

    override suspend fun addProductService(service: ProductService): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership
            val shopSnapshot = shopsRef.child(service.shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only add services to your own shop")
            }

            val serviceId = productServicesRef.child(service.shopId).push().key
                ?: return Resource.Error("Could not create service ID")

            val newService = service.copy(serviceId = serviceId)
            productServicesRef.child(service.shopId).child(serviceId).setValue(newService).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to add product service")
        }
    }

    override suspend fun updateProductService(service: ProductService): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership
            val shopSnapshot = shopsRef.child(service.shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only update services in your own shop")
            }

            productServicesRef.child(service.shopId).child(service.serviceId).setValue(service).await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to update product service")
        }
    }

    override suspend fun deleteProductService(shopId: String, serviceId: String): Resource<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) return Resource.Error("User not logged in")

            // Verify ownership
            val shopSnapshot = shopsRef.child(shopId).get().await()
            val shop = shopSnapshot.getValue(Shop::class.java)
            if (shop?.ownerUserId != currentUser.uid) {
                return Resource.Error("You can only delete services from your own shop")
            }

            productServicesRef.child(shopId).child(serviceId).removeValue().await()
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Failed to delete product service")
        }
    }
}
