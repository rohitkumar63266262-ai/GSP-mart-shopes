package com.example.ui

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CartItem
import com.example.data.CategoryItem
import com.example.data.CustomerAddress
import com.example.data.DefaultCatalog
import com.example.data.OrderRecord
import com.example.data.ProductItem
import com.example.data.StoreRepository
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StoreTab {
    HOME,
    CATEGORIES,
    CART,
    ACCOUNT
}

@Immutable
data class StoreUiFeedback(
    val message: String,
    val isError: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class StoreViewModel(
    private val repository: StoreRepository,
    val currentUserId: String,
    val currentUserEmail: String?,
    val currentUserName: String?,
    val isEmailVerified: Boolean
) : ViewModel() {

    val isVerifiedAdminAccount: Boolean =
        isEmailVerified && currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    private val _liveCategoriesEmpty = MutableStateFlow(false)
    private val _liveProductsEmpty = MutableStateFlow(false)

    val isUsingDefaultCatalog: StateFlow<Boolean> =
        combine(_liveCategoriesEmpty, _liveProductsEmpty) { catsEmpty, prodsEmpty ->
            catsEmpty || prodsEmpty
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = false
        )

    // --- LIVE FIRESTORE STREAMS (Instant starter render + seamless live sync, zero loading flicker) ---

    val storeSettings: StateFlow<StoreSettings> = repository.observeStoreSettings()
        .unwrapFirestoreErrors(
            tag = "StoreSettings",
            fallbackValue = StoreSettings()
        )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = StoreSettings()
        )

    val categoriesState: StateFlow<UiState<List<CategoryItem>>> = repository.observeCategories()
        .onEach { _liveCategoriesEmpty.value = it.isEmpty() }
        .map<List<CategoryItem>, UiState<List<CategoryItem>>> { list ->
            UiState.Success(list.ifEmpty { DefaultCatalog.categories })
        }
        .catchFirestoreToUiState("Categories")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(DefaultCatalog.categories)
        )

    val productsState: StateFlow<UiState<List<ProductItem>>> = repository.observeProducts()
        .onEach { _liveProductsEmpty.value = it.isEmpty() }
        .map<List<ProductItem>, UiState<List<ProductItem>>> { list ->
            UiState.Success(list.ifEmpty { DefaultCatalog.products })
        }
        .catchFirestoreToUiState("Products")
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(DefaultCatalog.products)
        )

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .unwrapFirestoreErrors(
            tag = "UserProfile",
            fallbackValue = null
        )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val customerOrdersState: StateFlow<UiState<List<OrderRecord>>> =
        repository.observeUserOrders(currentUserId)
            .map<List<OrderRecord>, UiState<List<OrderRecord>>> { UiState.Success(it) }
            .catchFirestoreToUiState("UserOrders")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Success(emptyList())
            )

    private val _showAdminStudio = MutableStateFlow(false)
    val showAdminStudio: StateFlow<Boolean> = _showAdminStudio.asStateFlow()

    val adminOrdersState: StateFlow<UiState<List<OrderRecord>>> = _showAdminStudio
        .flatMapLatest { studioOpen ->
            if (studioOpen && isVerifiedAdminAccount) {
                repository.observeAllOrdersForAdmin()
                    .map<List<OrderRecord>, UiState<List<OrderRecord>>> { UiState.Success(it) }
                    .catchFirestoreToUiState("AdminOrders")
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    // --- LOCAL STOREFRONT UI STATE ---

    private val _activeTab = MutableStateFlow(StoreTab.HOME)
    val activeTab: StateFlow<StoreTab> = _activeTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    // Pre-computed O(1) lookup maps & totals for jank-free 60fps list rendering
    val cartQtyByProductId: StateFlow<Map<String, Int>> = _cartItems
        .map { items -> items.associate { it.product.id to it.qty } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val cartCount: StateFlow<Int> = _cartItems
        .map { items -> items.sumOf { it.qty } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0
        )

    val cartSubtotal: StateFlow<Long> = _cartItems
        .map { items -> items.sumOf { it.lineTotal } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    val cartTotalSavings: StateFlow<Long> = _cartItems
        .map { items -> items.sumOf { it.lineSavings } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    val productCountByCategory: StateFlow<Map<String, Int>> = productsState
        .map { state ->
            val list = effectiveProducts(state)
            list.groupingBy { it.category.lowercase() }.eachCount()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = DefaultCatalog.products.groupingBy { it.category.lowercase() }.eachCount()
        )

    private val _localAddressOverride = MutableStateFlow<CustomerAddress?>(null)
    val localAddressOverride: StateFlow<CustomerAddress?> = _localAddressOverride.asStateFlow()

    private val _showAddressDialog = MutableStateFlow(false)
    val showAddressDialog: StateFlow<Boolean> = _showAddressDialog.asStateFlow()

    private val _showAdminLoginDialog = MutableStateFlow(false)
    val showAdminLoginDialog: StateFlow<Boolean> = _showAdminLoginDialog.asStateFlow()

    private val _showSupportDialog = MutableStateFlow(false)
    val showSupportDialog: StateFlow<Boolean> = _showSupportDialog.asStateFlow()

    private val _isPlacingOrder = MutableStateFlow(false)
    val isPlacingOrder: StateFlow<Boolean> = _isPlacingOrder.asStateFlow()

    private val _orderFeedback = MutableStateFlow<StoreUiFeedback?>(null)
    val orderFeedback: StateFlow<StoreUiFeedback?> = _orderFeedback.asStateFlow()

    private val _adminFeedback = MutableStateFlow<StoreUiFeedback?>(null)
    val adminFeedback: StateFlow<StoreUiFeedback?> = _adminFeedback.asStateFlow()

    // --- HELPER ACCESSORS ---

    fun effectiveCategories(state: UiState<List<CategoryItem>>): List<CategoryItem> {
        return when (state) {
            is UiState.Success -> state.data.ifEmpty { DefaultCatalog.categories }
            else -> DefaultCatalog.categories
        }
    }

    fun effectiveProducts(state: UiState<List<ProductItem>>): List<ProductItem> {
        return when (state) {
            is UiState.Success -> state.data.ifEmpty { DefaultCatalog.products }
            else -> DefaultCatalog.products
        }
    }

    fun isSecretAdminCodeActive(query: String): Boolean {
        val trimmed = query.trim()
        return trimmed == SECRET_ADMIN_CODE || trimmed == "3018" || trimmed == "4015"
    }

    // --- NAVIGATION & FILTERS ---

    fun selectTab(tab: StoreTab) {
        _activeTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun filterByCategory(categoryName: String) {
        _selectedCategory.value = categoryName
        _activeTab.value = StoreTab.HOME
    }

    fun clearCategoryFilter() {
        _selectedCategory.value = CATEGORY_ALL
    }

    // --- CART ACTIONS ---

    fun addToCart(product: ProductItem) {
        _cartItems.update { current ->
            val idx = current.indexOfFirst { it.product.id == product.id }
            if (idx >= 0) {
                current.toMutableList().apply {
                    this[idx] = this[idx].copy(qty = this[idx].qty + 1)
                }
            } else {
                current + CartItem(product = product, qty = 1)
            }
        }
        _orderFeedback.value = null
    }

    fun buyNow(product: ProductItem) {
        _cartItems.update { current ->
            if (current.any { it.product.id == product.id }) current
            else current + CartItem(product = product, qty = 1)
        }
        _activeTab.value = StoreTab.CART
        val activeAddress = currentEffectiveAddress()
        if (activeAddress == null || !activeAddress.isComplete()) {
            _showAddressDialog.value = true
        }
    }

    fun changeCartQuantity(productId: String, delta: Int) {
        _cartItems.update { current ->
            current.mapNotNull { item ->
                if (item.product.id == productId) {
                    val newQty = item.qty + delta
                    if (newQty <= 0) null else item.copy(qty = newQty)
                } else {
                    item
                }
            }
        }
    }

    fun removeFromCart(productId: String) {
        _cartItems.update { current -> current.filterNot { it.product.id == productId } }
    }

    fun currentEffectiveAddress(): CustomerAddress? {
        val fromCloud = userProfile.value?.toAddress()?.takeIf { it.isComplete() }
        return fromCloud ?: _localAddressOverride.value?.takeIf { it.isComplete() }
    }

    // --- DIALOG CONTROLS ---

    fun openAddressDialog() {
        _showAddressDialog.value = true
    }

    fun closeAddressDialog() {
        _showAddressDialog.value = false
    }

    fun openAdminLoginDialog() {
        _showAdminLoginDialog.value = true
    }

    fun closeAdminLoginDialog() {
        _showAdminLoginDialog.value = false
    }

    fun openAdminStudioAfterGoogleSignIn() {
        _showAdminLoginDialog.value = false
        if (isVerifiedAdminAccount) {
            _showAdminStudio.value = true
            _adminFeedback.value = null
        }
    }

    fun closeAdminStudio() {
        _showAdminStudio.value = false
        _searchQuery.value = ""
        _adminFeedback.value = null
    }

    fun openSupportDialog() {
        _showSupportDialog.value = true
    }

    fun closeSupportDialog() {
        _showSupportDialog.value = false
    }

    fun clearOrderFeedback() {
        _orderFeedback.value = null
    }

    fun clearAdminFeedback() {
        _adminFeedback.value = null
    }

    // --- CUSTOMER FIRESTORE WRITES ---

    fun saveCustomerAddress(address: CustomerAddress, onComplete: (Boolean) -> Unit = {}) {
        _localAddressOverride.value = address
        viewModelScope.launch {
            val result = repository.saveUserProfile(address)
            if (result.isSuccess) {
                _showAddressDialog.value = false
                onComplete(true)
            } else {
                _orderFeedback.value = StoreUiFeedback(
                    message = result.exceptionOrNull()?.localizedMessage ?: "Failed to save delivery details.",
                    isError = true
                )
                onComplete(false)
            }
        }
    }

    fun placeCustomerOrder() {
        val items = _cartItems.value
        if (items.isEmpty()) {
            _orderFeedback.value = StoreUiFeedback(
                message = "Your cart is empty! Add items first.",
                isError = true
            )
            return
        }
        val address = currentEffectiveAddress()
        if (address == null || !address.isComplete()) {
            _showAddressDialog.value = true
            return
        }
        if (_isPlacingOrder.value) return

        val subtotal = items.sumOf { it.lineTotal }
        val deliveryFee = storeSettings.value.deliveryFee
        val total = subtotal + deliveryFee
        val itemsSummary = items.joinToString(", ") { "${it.product.name} (x${it.qty})" }

        _isPlacingOrder.value = true
        viewModelScope.launch {
            val result = repository.placeOrder(
                address = address,
                itemsSummary = itemsSummary,
                totalAmount = total
            )
            _isPlacingOrder.value = false
            if (result.isSuccess) {
                val orderCode = result.getOrThrow()
                _cartItems.value = emptyList()
                _orderFeedback.value = StoreUiFeedback(
                    message = "Order #$orderCode placed & synced to Firebase Live!",
                    isError = false
                )
            } else {
                _orderFeedback.value = StoreUiFeedback(
                    message = result.exceptionOrNull()?.localizedMessage ?: "Could not place order.",
                    isError = true
                )
            }
        }
    }

    fun cancelOwnPendingOrder(orderId: String) {
        viewModelScope.launch {
            val result = repository.cancelOwnPendingOrder(orderId)
            if (result.isFailure) {
                _orderFeedback.value = StoreUiFeedback(
                    message = result.exceptionOrNull()?.localizedMessage ?: "Unable to cancel order.",
                    isError = true
                )
            }
        }
    }

    // --- ADMIN STUDIO FIRESTORE WRITES ---

    fun saveStoreSettings(brandName: String, deliveryFee: Long, primaryColorHex: String) {
        viewModelScope.launch {
            val res = repository.saveStoreSettings(brandName, deliveryFee, primaryColorHex)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Store settings updated live across Firebase!")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Permission denied updating settings.",
                    isError = true
                )
            }
        }
    }

    fun addProduct(
        name: String,
        category: String,
        price: Long,
        discount: Long,
        imgDataUrl: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.addProduct(name, category, price, discount, imgDataUrl)
            if (res.isSuccess) {
                _adminFeedback.value = StoreUiFeedback("Product added to Firebase Live!")
                onSuccess()
            } else {
                _adminFeedback.value = StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to add product.",
                    isError = true
                )
            }
        }
    }

    fun updateProductPrice(productId: String, newPrice: Long) {
        viewModelScope.launch {
            val res = repository.updateProductPrice(productId, newPrice)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Product price updated to ₹$newPrice")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to update price.",
                    isError = true
                )
            }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            val res = repository.deleteProduct(productId)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Product removed from catalog.")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to delete product.",
                    isError = true
                )
            }
        }
    }

    fun addCategory(
        name: String,
        icon: String,
        imgDataUrl: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.addCategory(name, icon, imgDataUrl)
            if (res.isSuccess) {
                _adminFeedback.value = StoreUiFeedback("Category added to Firebase Live!")
                onSuccess()
            } else {
                _adminFeedback.value = StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to add category.",
                    isError = true
                )
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            val res = repository.deleteCategory(categoryId)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Category deleted.")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to delete category.",
                    isError = true
                )
            }
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: String) {
        viewModelScope.launch {
            val res = repository.updateOrderStatus(orderId, newStatus)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Order updated to $newStatus")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to update order status.",
                    isError = true
                )
            }
        }
    }

    fun deleteOrder(orderId: String) {
        viewModelScope.launch {
            val res = repository.deleteOrder(orderId)
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Order deleted.")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Failed to delete order.",
                    isError = true
                )
            }
        }
    }

    fun seedDefaultCatalog() {
        viewModelScope.launch {
            val res = repository.seedDefaultCatalogIfEmpty()
            _adminFeedback.value = if (res.isSuccess) {
                StoreUiFeedback("Starter categories & products synced to Firebase!")
            } else {
                StoreUiFeedback(
                    res.exceptionOrNull()?.localizedMessage ?: "Could not seed catalog.",
                    isError = true
                )
            }
        }
    }

    fun showAdminNotice(message: String, isError: Boolean = false) {
        _adminFeedback.value = StoreUiFeedback(message, isError)
    }

    // --- TWO-TIER FLOW ERROR HELPERS ---

    private fun <T> Flow<UiState<T>>.catchFirestoreToUiState(tag: String): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $tag", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync $tag"))
        }

    private fun <T> Flow<T>.unwrapFirestoreErrors(tag: String, fallbackValue: T): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing $tag", rootError)
            emit(fallbackValue)
        }

    companion object {
        private const val TAG = "StoreViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
        const val CATEGORY_ALL = "All"
        const val SECRET_ADMIN_CODE = "40153018"
        const val ADMIN_EMAIL = "yadavkundanyadav81@gmail.com"
        const val OWNER_ACCESS_DENIED_MSG =
            "Access Denied: सिर्फ स्टोर ओनर (गिराज कुमार) ही इसे खोल सकते हैं!"

        fun isAuthorizedAdminEmail(email: String?, isVerified: Boolean): Boolean =
            isVerified && email.equals(ADMIN_EMAIL, ignoreCase = true)
    }
}
