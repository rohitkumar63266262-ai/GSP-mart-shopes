package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class StoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.logFirestoreStreamErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- REALTIME OBSERVATION FLOWS ---

    fun observeStoreSettings(): Flow<StoreSettings> = flow {
        val uid = requireUserId()
        val path = "store_settings/default"
        emitAll(
            db.collection("store_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: StoreSettings()
                    } else {
                        StoreSettings()
                    }
                }
                .logFirestoreStreamErrors(uid, OperationType.GET, path)
        )
    }

    fun observeCategories(): Flow<List<CategoryItem>> = flow {
        val uid = requireUserId()
        val path = "categories"
        emitAll(
            db.collection("categories")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeProducts(): Flow<List<ProductItem>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for profile observation." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .logFirestoreStreamErrors(uid, OperationType.GET, path)
        )
    }

    fun observeUserOrders(userId: String): Flow<List<OrderRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch for order observation." }
        val path = "orders"
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeAllOrdersForAdmin(): Flow<List<OrderRecord>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        OrderRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamErrors(uid, OperationType.LIST, path)
        )
    }

    // --- CUSTOMER MUTATIONS ---

    suspend fun saveUserProfile(address: CustomerAddress): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            require(address.isComplete()) { "Please fill all 5 delivery fields accurately." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "name" to address.name.trim().take(100),
                        "phone" to address.phone.trim(),
                        "house" to address.house.trim().take(200),
                        "city" to address.city.trim().take(100),
                        "pincode" to address.pincode.trim(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to address.name.trim().take(100),
                        "phone" to address.phone.trim(),
                        "house" to address.house.trim().take(200),
                        "city" to address.city.trim().take(100),
                        "pincode" to address.pincode.trim(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        address: CustomerAddress,
        itemsSummary: String,
        totalAmount: Long
    ): Result<String> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(address.isComplete()) { "Complete delivery details are required." }
            require(itemsSummary.isNotBlank() && itemsSummary.length <= 2000) {
                "Invalid order items summary."
            }
            require(totalAmount in 1L..10_000_000L) { "Invalid order total." }

            val orderCode = Random.nextInt(1000, 9999).toString()
            val docRef = db.collection("orders").document()
            docPath = docRef.path
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

            val payload = mapOf(
                "userId" to uid,
                "orderCode" to orderCode,
                "customer" to address.toFirestoreMap(),
                "items" to itemsSummary.trim().take(2000),
                "total" to totalAmount,
                "status" to OrderStatus.PENDING.label,
                "date" to today,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(orderCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOwnPendingOrder(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.label,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN MUTATIONS ---

    suspend fun saveStoreSettings(
        brandName: String,
        deliveryFee: Long,
        primaryColorHex: String
    ): Result<Unit> {
        val docPath = "store_settings/default"
        return try {
            requireUserId()
            val cleanBrand = brandName.trim().take(60)
            require(cleanBrand.isNotEmpty()) { "Brand name cannot be empty." }
            require(deliveryFee in 0L..10_000L) { "Delivery charge must be between ₹0 and ₹10,000." }
            val cleanHex = primaryColorHex.trim().uppercase(Locale.US)
            require(cleanHex.matches(Regex("^#[0-9A-F]{6}$"))) { "Invalid hex color." }

            val docRef = db.collection("store_settings").document("default")
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "brandName" to cleanBrand,
                        "deliveryFee" to deliveryFee,
                        "primaryColorHex" to cleanHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "brandName" to cleanBrand,
                        "deliveryFee" to deliveryFee,
                        "primaryColorHex" to cleanHex,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addCategory(
        name: String,
        icon: String,
        imgDataUrl: String
    ): Result<Unit> {
        var docPath = "categories"
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            val cleanIcon = icon.trim().ifEmpty { "🛍️" }.take(16)
            require(cleanName.isNotEmpty()) { "Category name cannot be empty." }
            require(imgDataUrl.length <= 250_000) { "Compressed photo is too large." }

            val docRef = db.collection("categories").document()
            docPath = docRef.path
            val rawMap = mutableMapOf<String, Any>(
                "name" to cleanName,
                "icon" to cleanIcon,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (imgDataUrl.isNotBlank()) {
                rawMap["img"] = imgDataUrl
            }
            docRef.set(rawMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> {
        val docPath = "categories/$categoryId"
        return try {
            requireUserId()
            require(categoryId.isNotBlank() && !categoryId.startsWith("default_")) {
                "Cannot delete starter preview item before seeding."
            }
            db.collection("categories").document(categoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addProduct(
        name: String,
        category: String,
        price: Long,
        discount: Long,
        imgDataUrl: String
    ): Result<Unit> {
        var docPath = "products"
        return try {
            requireUserId()
            val cleanName = name.trim().take(120)
            val cleanCat = category.trim().ifEmpty { "General" }.take(80)
            require(cleanName.isNotEmpty()) { "Product name cannot be empty." }
            require(price in 1L..1_000_000L) { "Price must be greater than ₹0." }
            require(discount in 0L..95L) { "Discount must be between 0% and 95%." }
            require(imgDataUrl.length <= 250_000) { "Compressed photo is too large." }

            val docRef = db.collection("products").document()
            docPath = docRef.path
            val rawMap = mutableMapOf<String, Any>(
                "name" to cleanName,
                "category" to cleanCat,
                "price" to price,
                "discount" to discount,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (imgDataUrl.isNotBlank()) {
                rawMap["img"] = imgDataUrl
            }
            docRef.set(rawMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProductPrice(productId: String, newPrice: Long): Result<Unit> {
        val docPath = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank() && !productId.startsWith("default_")) {
                "Seed starter catalog to Firestore first to edit prices."
            }
            require(newPrice in 1L..1_000_000L) { "Price must be greater than ₹0." }
            db.collection("products").document(productId).update(
                mapOf(
                    "price" to newPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val docPath = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank() && !productId.startsWith("default_")) {
                "Cannot delete starter preview item before seeding."
            }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            val validatedStatus = OrderStatus.fromRaw(newStatus).label
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to validatedStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultCatalogIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            val catSnap = db.collection("categories").whereEqualTo("active", true).limit(1).get().await()
            if (catSnap.isEmpty) {
                for (cat in DefaultCatalog.categories) {
                    db.collection("categories").document().set(
                        mapOf(
                            "name" to cat.name,
                            "icon" to cat.icon,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val prodSnap = db.collection("products").whereEqualTo("active", true).limit(1).get().await()
            if (prodSnap.isEmpty) {
                for (prod in DefaultCatalog.products) {
                    db.collection("products").document().set(
                        mapOf(
                            "name" to prod.name,
                            "category" to prod.category,
                            "price" to prod.price,
                            "discount" to prod.discount,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "catalog_seed")
            Result.failure(e)
        }
    }
}
