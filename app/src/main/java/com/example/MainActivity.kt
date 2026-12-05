package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.data.StoreRepository
import com.example.data.UiState
import com.example.ui.StoreTab
import com.example.ui.StoreViewModel
import com.example.ui.admin.AdminLoginDialog
import com.example.ui.admin.AdminStudioScreen
import com.example.ui.auth.AuthScreen
import com.example.ui.components.FloatingCartBar
import com.example.ui.components.StoreHeader
import com.example.ui.screens.AccountTabContent
import com.example.ui.screens.AddressDialog
import com.example.ui.screens.CartTabContent
import com.example.ui.screens.CategoriesTabContent
import com.example.ui.screens.CustomerSupportDialog
import com.example.ui.screens.HomeTabContent
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.GspMartTheme
import com.example.ui.theme.Ink500
import com.example.ui.theme.Ink950
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueTint
import com.example.ui.theme.SunshineYellow
import com.example.ui.theme.parseHexColorOrDefault
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.example.auth.FirebaseBootstrap.ensureInitialized(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            GspMartRoot()
        }
    }
}

@Composable
private fun GspMartRoot() {
    val auth = remember { Firebase.auth }
    val rootScope = rememberCoroutineScope()
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var pendingOpenAdminStudio by remember { mutableStateOf(false) }
    var authAlertMessage by remember { mutableStateOf<String?>(null) }

    val user = currentUser
    if (user == null) {
        GspMartTheme(brandColor = RoyalBlue, accentColor = SunshineYellow) {
            AuthScreen(
                externalErrorMessage = authAlertMessage,
                onClearExternalError = { authAlertMessage = null },
                onAuthSuccess = { authAlertMessage = null }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedStorefront(
                user = user,
                rootScope = rootScope,
                openAdminStudioOnStart = pendingOpenAdminStudio,
                onAdminStudioStartHandled = { pendingOpenAdminStudio = false },
                onRequestOpenAdminAfterGoogleSignIn = { pendingOpenAdminStudio = true },
                onUnauthorizedAdminAttempt = { msg ->
                    pendingOpenAdminStudio = false
                    authAlertMessage = msg
                }
            )
        }
    }
}

private data class NavDestination(
    val tab: StoreTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val STORE_DESTINATIONS = listOf(
    NavDestination(StoreTab.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavDestination(StoreTab.CATEGORIES, R.string.nav_categories, Icons.Filled.Category, Icons.Outlined.Category, "nav_categories"),
    NavDestination(StoreTab.CART, R.string.nav_cart, Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_cart"),
    NavDestination(StoreTab.ACCOUNT, R.string.nav_account, Icons.Filled.Person, Icons.Outlined.Person, "nav_account")
)

@Composable
private fun AuthenticatedStorefront(
    user: FirebaseUser,
    rootScope: kotlinx.coroutines.CoroutineScope,
    openAdminStudioOnStart: Boolean,
    onAdminStudioStartHandled: () -> Unit,
    onRequestOpenAdminAfterGoogleSignIn: () -> Unit,
    onUnauthorizedAdminAttempt: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StoreViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                StoreViewModel(
                    repository = StoreRepository(db),
                    currentUserId = user.uid,
                    currentUserEmail = user.email,
                    currentUserName = user.displayName,
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    LaunchedEffect(openAdminStudioOnStart, user.uid) {
        if (openAdminStudioOnStart) {
            viewModel.openAdminStudioAfterGoogleSignIn()
            onAdminStudioStartHandled()
        }
    }

    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val isUsingDefaultCatalog by viewModel.isUsingDefaultCatalog.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val customerOrdersState by viewModel.customerOrdersState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val cartQtyByProductId by viewModel.cartQtyByProductId.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartCount.collectAsStateWithLifecycle()
    val cartSubtotal by viewModel.cartSubtotal.collectAsStateWithLifecycle()
    val cartTotalSavings by viewModel.cartTotalSavings.collectAsStateWithLifecycle()
    val productCountByCategory by viewModel.productCountByCategory.collectAsStateWithLifecycle()

    val localAddress by viewModel.localAddressOverride.collectAsStateWithLifecycle()
    val showAddressDialog by viewModel.showAddressDialog.collectAsStateWithLifecycle()
    val showAdminLoginDialog by viewModel.showAdminLoginDialog.collectAsStateWithLifecycle()
    val showAdminStudio by viewModel.showAdminStudio.collectAsStateWithLifecycle()
    val showSupportDialog by viewModel.showSupportDialog.collectAsStateWithLifecycle()
    val isPlacingOrder by viewModel.isPlacingOrder.collectAsStateWithLifecycle()
    val orderFeedback by viewModel.orderFeedback.collectAsStateWithLifecycle()
    val adminFeedback by viewModel.adminFeedback.collectAsStateWithLifecycle()

    val categories = remember(categoriesState) { viewModel.effectiveCategories(categoriesState) }
    val products = remember(productsState) { viewModel.effectiveProducts(productsState) }
    val effectiveAddress = remember(userProfile, localAddress) {
        userProfile?.toAddress()?.takeIf { it.isComplete() }
            ?: localAddress?.takeIf { it.isComplete() }
    }
    val isSecretAdminActive = viewModel.isSecretAdminCodeActive(searchQuery)

    // Default to Royal Blue (#1769D2); migrate legacy template default (#F59E0B) cleanly
    val brandColor = remember(storeSettings.primaryColorHex) {
        val hex = storeSettings.primaryColorHex.trim()
        if (hex.equals("#F59E0B", ignoreCase = true) || hex.isBlank()) {
            RoyalBlue
        } else {
            parseHexColorOrDefault(hex, RoyalBlue)
        }
    }

    val showFloatingCart = cartCount > 0 && (activeTab == StoreTab.HOME || activeTab == StoreTab.CATEGORIES)

    if (activeTab != StoreTab.HOME && !showAdminStudio) {
        BackHandler { viewModel.selectTab(StoreTab.HOME) }
    }

    GspMartTheme(brandColor = brandColor, accentColor = SunshineYellow) {
        if (showAdminStudio) {
            AdminStudioScreen(
                isVerifiedAdminAccount = viewModel.isVerifiedAdminAccount,
                currentUserEmail = user.email,
                storeSettings = storeSettings,
                categories = categories,
                products = products,
                isUsingDefaultCatalog = isUsingDefaultCatalog,
                ordersState = adminOrdersState,
                adminFeedback = adminFeedback,
                onClose = { viewModel.closeAdminStudio() },
                onSwitchAdminGmail = {
                    com.example.auth.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = { signedIn ->
                            if (StoreViewModel.isAuthorizedAdminEmail(
                                    signedIn.email,
                                    signedIn.isEmailVerified
                                )
                            ) {
                                onRequestOpenAdminAfterGoogleSignIn()
                                viewModel.openAdminStudioAfterGoogleSignIn()
                            } else {
                                viewModel.closeAdminStudio()
                                onUnauthorizedAdminAttempt(StoreViewModel.OWNER_ACCESS_DENIED_MSG)
                                performSignOut(
                                    credentialManager = credentialManager,
                                    scope = rootScope
                                )
                            }
                        },
                        onAuthError = { msg ->
                            viewModel.showAdminNotice("Google Login Error: $msg", true)
                        },
                        scope = rootScope,
                        onAuthCancelled = {},
                        forceAccountPicker = true
                    )
                },
                onSeedCatalog = { viewModel.seedDefaultCatalog() },
                onSaveStoreSettings = { brand, fee, hex -> viewModel.saveStoreSettings(brand, fee, hex) },
                onAddProduct = { name, cat, price, disc, img, onOk ->
                    viewModel.addProduct(name, cat, price, disc, img, onOk)
                },
                onUpdateProductPrice = { id, price -> viewModel.updateProductPrice(id, price) },
                onDeleteProduct = { id -> viewModel.deleteProduct(id) },
                onAddCategory = { name, icon, img, onOk ->
                    viewModel.addCategory(name, icon, img, onOk)
                },
                onDeleteCategory = { id -> viewModel.deleteCategory(id) },
                onUpdateOrderStatus = { id, status -> viewModel.updateOrderStatus(id, status) },
                onDeleteOrder = { id -> viewModel.deleteOrder(id) },
                onAdminNotice = { msg, err -> viewModel.showAdminNotice(msg, err) }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = CanvasWhite,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (!useNavRail) {
                            Column {
                                HorizontalDivider(color = BorderLight)
                                NavigationBar(
                                    containerColor = Color.White,
                                    tonalElevation = 0.dp
                                ) {
                                    STORE_DESTINATIONS.forEach { dest ->
                                        val selected = activeTab == dest.tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.selectTab(dest.tab) },
                                            icon = {
                                                NavTabIcon(
                                                    dest = dest,
                                                    selected = selected,
                                                    cartCount = cartCount
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = RoyalBlueTint,
                                                unselectedIconColor = Ink500,
                                                unselectedTextColor = Ink500
                                            ),
                                            modifier = Modifier.testTag(dest.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = Color.White,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                STORE_DESTINATIONS.forEach { dest ->
                                    val selected = activeTab == dest.tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            NavTabIcon(
                                                dest = dest,
                                                selected = selected,
                                                cartCount = cartCount
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = RoyalBlueTint,
                                            unselectedIconColor = Ink500,
                                            unselectedTextColor = Ink500
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(CanvasWhite)
                        ) {
                            StoreHeader(
                                brandName = storeSettings.brandName,
                                cartCount = cartCount,
                                address = effectiveAddress,
                                searchQuery = searchQuery,
                                showSecretAdminBanner = isSecretAdminActive,
                                onSearchQueryChange = { viewModel.updateSearchQuery(it) },
                                onCartClick = { viewModel.selectTab(StoreTab.CART) },
                                onAddressClick = { viewModel.openAddressDialog() },
                                onAdminBannerClick = { viewModel.openAdminLoginDialog() }
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                when (activeTab) {
                                    StoreTab.HOME -> {
                                        val catalogError = (productsState as? UiState.Error)?.message
                                            ?: (categoriesState as? UiState.Error)?.message
                                        HomeTabContent(
                                            brandName = storeSettings.brandName,
                                            categories = categories,
                                            products = products,
                                            cartQtyByProductId = cartQtyByProductId,
                                            selectedCategory = selectedCategory,
                                            searchQuery = searchQuery,
                                            isSecretCodeActive = isSecretAdminActive,
                                            catalogError = catalogError,
                                            hasFloatingCartBar = showFloatingCart,
                                            onViewAllCategories = { viewModel.selectTab(StoreTab.CATEGORIES) },
                                            onSelectCategory = { viewModel.filterByCategory(it) },
                                            onClearCategoryFilter = { viewModel.clearCategoryFilter() },
                                            onAddToCart = { viewModel.addToCart(it) },
                                            onChangeCartQty = { id, delta -> viewModel.changeCartQuantity(id, delta) },
                                            onBuyNow = { viewModel.buyNow(it) }
                                        )
                                    }

                                    StoreTab.CATEGORIES -> {
                                        CategoriesTabContent(
                                            categories = categories,
                                            productCountByCategory = productCountByCategory,
                                            hasFloatingCartBar = showFloatingCart,
                                            onSelectCategory = { viewModel.filterByCategory(it) }
                                        )
                                    }

                                    StoreTab.CART -> {
                                        CartTabContent(
                                            cartItems = cartItems,
                                            cartSubtotal = cartSubtotal,
                                            cartSavings = cartTotalSavings,
                                            address = effectiveAddress,
                                            deliveryFeeConfig = storeSettings.deliveryFee,
                                            isPlacingOrder = isPlacingOrder,
                                            orderFeedback = orderFeedback,
                                            onChangeQty = { id, delta -> viewModel.changeCartQuantity(id, delta) },
                                            onRemoveItem = { id -> viewModel.removeFromCart(id) },
                                            onEditAddress = { viewModel.openAddressDialog() },
                                            onPlaceOrder = { viewModel.placeCustomerOrder() }
                                        )
                                    }

                                    StoreTab.ACCOUNT -> {
                                        AccountTabContent(
                                            brandName = storeSettings.brandName,
                                            userName = user.displayName ?: effectiveAddress?.name,
                                            userEmail = user.email,
                                            isVerifiedAdmin = viewModel.isVerifiedAdminAccount,
                                            ordersState = customerOrdersState,
                                            onEditAddress = { viewModel.openAddressDialog() },
                                            onOpenSupport = { viewModel.openSupportDialog() },
                                            onCancelPendingOrder = { viewModel.cancelOwnPendingOrder(it) },
                                            onSignOut = {
                                                performSignOut(
                                                    credentialManager = credentialManager,
                                                    scope = rootScope
                                                )
                                            }
                                        )
                                    }
                                }

                                // Blinkit / Zepto Sticky Floating Cart Bar
                                FloatingCartBar(
                                    cartCount = cartCount,
                                    cartSubtotal = cartSubtotal,
                                    cartSavings = cartTotalSavings,
                                    visible = showFloatingCart,
                                    onViewCart = { viewModel.selectTab(StoreTab.CART) },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showAddressDialog) {
            AddressDialog(
                initialAddress = effectiveAddress,
                onDismiss = { viewModel.closeAddressDialog() },
                onSave = { address -> viewModel.saveCustomerAddress(address) }
            )
        }

        if (showAdminLoginDialog) {
            AdminLoginDialog(
                authScope = rootScope,
                onDismiss = { viewModel.closeAdminLoginDialog() },
                onAdminGoogleSignInVerified = {
                    onRequestOpenAdminAfterGoogleSignIn()
                    viewModel.openAdminStudioAfterGoogleSignIn()
                },
                onUnauthorizedAdminAttempt = onUnauthorizedAdminAttempt
            )
        }

        if (showSupportDialog) {
            CustomerSupportDialog(onDismiss = { viewModel.closeSupportDialog() })
        }
    }
}

@Composable
private fun NavTabIcon(
    dest: NavDestination,
    selected: Boolean,
    cartCount: Int
) {
    val iconVector = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.tab == StoreTab.CART && cartCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = SunshineYellow,
                    contentColor = Ink950
                ) {
                    Text(
                        text = if (cartCount > 99) "99+" else cartCount.toString(),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        ) {
            Icon(iconVector, contentDescription = null)
        }
    } else {
        Icon(iconVector, contentDescription = null)
    }
}
