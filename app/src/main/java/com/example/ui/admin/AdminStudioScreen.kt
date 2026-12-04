package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CategoryItem
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.ProductItem
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.ui.StoreUiFeedback
import com.example.ui.components.StoreImage
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.Emerald200
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Ink950
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red600
import com.example.ui.theme.Red700
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBorder
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.RoyalBlueTint
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate700
import com.example.ui.theme.Slate900
import com.example.ui.theme.Slate950
import com.example.ui.theme.SunshineYellow
import com.example.ui.theme.SunshineYellowBorder
import com.example.ui.theme.SunshineYellowTint
import com.example.ui.theme.parseHexColorOrDefault
import com.example.util.CsvExporter
import com.example.util.ImageCompressor
import kotlinx.coroutines.launch

private val THEME_COLOR_PRESETS = listOf(
    "#1769D2" to "Royal Blue",
    "#FFC928" to "Sunshine Yellow",
    "#059669" to "Emerald",
    "#DC2626" to "Crimson",
    "#0D9488" to "Teal",
    "#EA580C" to "Orange",
    "#7C3AED" to "Violet"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminStudioScreen(
    isVerifiedAdminAccount: Boolean,
    currentUserEmail: String?,
    storeSettings: StoreSettings,
    categories: List<CategoryItem>,
    products: List<ProductItem>,
    isUsingDefaultCatalog: Boolean,
    ordersState: UiState<List<OrderRecord>>,
    adminFeedback: StoreUiFeedback?,
    onClose: () -> Unit,
    onSwitchAdminGmail: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveStoreSettings: (brandName: String, deliveryFee: Long, colorHex: String) -> Unit,
    onAddProduct: (name: String, category: String, price: Long, discount: Long, img: String, onSuccess: () -> Unit) -> Unit,
    onUpdateProductPrice: (productId: String, newPrice: Long) -> Unit,
    onDeleteProduct: (productId: String) -> Unit,
    onAddCategory: (name: String, icon: String, img: String, onSuccess: () -> Unit) -> Unit,
    onDeleteCategory: (categoryId: String) -> Unit,
    onUpdateOrderStatus: (orderId: String, newStatus: String) -> Unit,
    onDeleteOrder: (orderId: String) -> Unit,
    onAdminNotice: (message: String, isError: Boolean) -> Unit
) {
    BackHandler { onClose() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val totalOrders = orders.size
    val deliveredCount = remember(orders) { orders.count { it.parsedStatus == OrderStatus.DELIVERED } }
    val openPendingCount = remember(orders) {
        orders.count {
            it.parsedStatus == OrderStatus.PENDING ||
                it.parsedStatus == OrderStatus.PACKED ||
                it.parsedStatus == OrderStatus.SHIPPED
        }
    }
    val cancelledCount = remember(orders) { orders.count { it.parsedStatus == OrderStatus.CANCELLED } }

    var orderSearch by remember { mutableStateOf("") }
    var orderStatusFilter by remember { mutableStateOf("ALL") }
    var statusFilterExpanded by remember { mutableStateOf(false) }

    val filteredOrders = remember(orders, orderSearch, orderStatusFilter) {
        val q = orderSearch.trim().lowercase()
        orders.filter { o ->
            val matchesSearch = q.isEmpty() ||
                o.orderCode.lowercase().contains(q) ||
                o.customer.name.lowercase().contains(q) ||
                o.customer.phone.contains(q)
            val matchesStatus = orderStatusFilter == "ALL" ||
                o.status.equals(orderStatusFilter, ignoreCase = true)
            matchesSearch && matchesStatus
        }
    }

    // Store settings local draft
    var draftBrand by remember(storeSettings.brandName) { mutableStateOf(storeSettings.brandName) }
    var draftDeliveryFee by remember(storeSettings.deliveryFee) { mutableStateOf(storeSettings.deliveryFee.toString()) }
    var draftColorHex by remember(storeSettings.primaryColorHex) { mutableStateOf(storeSettings.primaryColorHex) }

    // Add product form state
    var newProdName by remember { mutableStateOf("") }
    var newProdCategory by remember { mutableStateOf(categories.firstOrNull()?.name ?: "General") }
    var prodCatMenuExpanded by remember { mutableStateOf(false) }
    var newProdPrice by remember { mutableStateOf("") }
    var newProdDiscount by remember { mutableStateOf("") }
    var newProdImgDataUrl by remember { mutableStateOf("") }

    // Add category form state
    var newCatName by remember { mutableStateOf("") }
    var newCatEmoji by remember { mutableStateOf("") }
    var newCatImgDataUrl by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker for Product Photo
    val prodPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = ImageCompressor.compressUriToDataUrl(context, uri)
                if (res.isSuccess) {
                    newProdImgDataUrl = res.getOrThrow()
                    onAdminNotice("Product photo auto-compressed & ready!", false)
                } else {
                    onAdminNotice(res.exceptionOrNull()?.localizedMessage ?: "Could not compress photo.", true)
                }
            }
        }
    }

    // Zero-permission Android Photo Picker for Category Photo
    val catPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = ImageCompressor.compressUriToDataUrl(context, uri)
                if (res.isSuccess) {
                    newCatImgDataUrl = res.getOrThrow()
                    onAdminNotice("Category photo auto-compressed & ready!", false)
                } else {
                    onAdminNotice(res.exceptionOrNull()?.localizedMessage ?: "Could not compress photo.", true)
                }
            }
        }
    }

    // Zero-permission Storage Access Framework CSV export
    val csvCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = CsvExporter.writeCsvToUri(context, uri, orders)
                if (res.isSuccess) {
                    onAdminNotice("Exported ${res.getOrThrow()} orders to CSV!", false)
                } else {
                    onAdminNotice(res.exceptionOrNull()?.localizedMessage ?: "CSV export failed.", true)
                }
            }
        }
    }

    Surface(
        color = CanvasWhite,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Crisp Royal Blue Sticky Admin Header
            Surface(
                color = RoyalBlue,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${storeSettings.brandName} — Live Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Firebase Firestore • Real-time Sync Active",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunshineYellow,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onClose,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SunshineYellow,
                            contentColor = Ink950
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier.testTag("admin_close_studio_button")
                    ) {
                        Text("Done & Close", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .widthIn(max = 840.dp)
            ) {
                if (!isVerifiedAdminAccount) {
                    item(key = "admin_readonly_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Red50,
                            border = BorderStroke(1.dp, Red200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Signed in as ${currentUserEmail ?: "customer"} (Read-Only). Switch to the owner Gmail for live admin changes.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Red700,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onSwitchAdminGmail,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Red600),
                                    modifier = Modifier.testTag("admin_switch_gmail_button")
                                ) {
                                    Text("Switch Gmail", color = Red700, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (adminFeedback != null) {
                    item(key = "admin_feedback_banner") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (adminFeedback.isError) Red50 else Emerald50,
                            border = BorderStroke(1.dp, if (adminFeedback.isError) Red200 else Emerald200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = adminFeedback.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (adminFeedback.isError) Red700 else Emerald700,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (isUsingDefaultCatalog && isVerifiedAdminAccount) {
                    item(key = "admin_seed_banner") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SunshineYellowTint,
                            border = BorderStroke(1.dp, SunshineYellowBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Your cloud catalog is empty. Sync starter groceries to Firestore?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink950,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = onSeedCatalog,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RoyalBlue,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("admin_seed_catalog_button")
                                ) {
                                    Text("Seed Now", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 1. KPI CARDS
                item(key = "admin_kpis") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "TOTAL ORDERS",
                                value = totalOrders.toString(),
                                bg = SunshineYellowTint,
                                border = SunshineYellowBorder,
                                textColor = Ink950,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "DELIVERED",
                                value = deliveredCount.toString(),
                                bg = Emerald50,
                                border = Emerald200,
                                textColor = Emerald700,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiCard(
                                label = "OPEN / PENDING",
                                value = openPendingCount.toString(),
                                bg = RoyalBlueTint,
                                border = RoyalBlueBorder,
                                textColor = RoyalBlue,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                label = "CANCELLED",
                                value = cancelledCount.toString(),
                                bg = Red50,
                                border = Red200,
                                textColor = Red700,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. LIVE CUSTOMER ORDERS & CSV EXPORT
                item(key = "admin_orders_section") {
                    AdminSectionCard(title = "Live Firebase Customer Orders & CSV Export") {
                        OutlinedTextField(
                            value = orderSearch,
                            onValueChange = { orderSearch = it },
                            label = { Text("Search Order ID, Name or Mobile") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_order_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = statusFilterExpanded,
                                onExpandedChange = { statusFilterExpanded = !statusFilterExpanded },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = if (orderStatusFilter == "ALL") "All Statuses" else orderStatusFilter,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Status Filter") },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusFilterExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = statusFilterExpanded,
                                    onDismissRequest = { statusFilterExpanded = false }
                                ) {
                                    listOf("ALL", "Pending", "Packed", "Shipped", "Delivered", "Cancelled").forEach { opt ->
                                        DropdownMenuItem(
                                            text = { Text(if (opt == "ALL") "All Statuses" else opt) },
                                            onClick = {
                                                orderStatusFilter = opt
                                                statusFilterExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    csvCreateLauncher.launch("GSP_Mart_Firebase_Orders.csv")
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Emerald600,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                modifier = Modifier.testTag("admin_export_csv_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("CSV", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (filteredOrders.isEmpty()) {
                            Text(
                                text = "No matching orders found in Firebase.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate400,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filteredOrders.forEach { order ->
                                    AdminOrderCard(
                                        order = order,
                                        onStatusChange = { newStatus -> onUpdateOrderStatus(order.id, newStatus) },
                                        onDelete = { onDeleteOrder(order.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. STORE SETTINGS & DELIVERY FEE
                item(key = "admin_settings_section") {
                    AdminSectionCard(title = "Store Settings & Custom Delivery Fee") {
                        OutlinedTextField(
                            value = draftBrand,
                            onValueChange = { draftBrand = it.take(60) },
                            label = { Text("Brand Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_brand_name_input")
                        )
                        OutlinedTextField(
                            value = draftDeliveryFee,
                            onValueChange = { draftDeliveryFee = it.filter(Char::isDigit).take(5) },
                            label = { Text("Delivery Charge (₹)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_delivery_fee_input")
                        )
                        Text(
                            text = "Theme Accent Color",
                            style = MaterialTheme.typography.labelMedium,
                            color = Slate700
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            THEME_COLOR_PRESETS.forEach { (hex, _) ->
                                val swatchColor = parseHexColorOrDefault(hex)
                                val selected = draftColorHex.equals(hex, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) Slate900 else Slate200,
                                            shape = CircleShape
                                        )
                                        .clickable { draftColorHex = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val fee = draftDeliveryFee.toLongOrNull() ?: 0L
                                onSaveStoreSettings(draftBrand, fee, draftColorHex)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Slate900,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_save_settings_button")
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save Store Settings to Firebase", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 4. ADD PRODUCT
                item {
                    AdminSectionCard(title = "Add Product (Auto-Compress Photo & Live Firebase)") {
                        OutlinedTextField(
                            value = newProdName,
                            onValueChange = { newProdName = it.take(120) },
                            label = { Text("Product Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_new_prod_name_input")
                        )

                        ExposedDropdownMenuBox(
                            expanded = prodCatMenuExpanded,
                            onExpandedChange = { prodCatMenuExpanded = !prodCatMenuExpanded }
                        ) {
                            OutlinedTextField(
                                value = newProdCategory,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Category") },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = prodCatMenuExpanded)
                                },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = prodCatMenuExpanded,
                                onDismissRequest = { prodCatMenuExpanded = false }
                            ) {
                                val options = (listOf("General") + categories.map { it.name }).distinct()
                                options.forEach { catName ->
                                    DropdownMenuItem(
                                        text = { Text(catName) },
                                        onClick = {
                                            newProdCategory = catName
                                            prodCatMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newProdPrice,
                                onValueChange = { newProdPrice = it.filter(Char::isDigit).take(7) },
                                label = { Text("Price (₹)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_new_prod_price_input")
                            )
                            OutlinedTextField(
                                value = newProdDiscount,
                                onValueChange = { newProdDiscount = it.filter(Char::isDigit).take(2) },
                                label = { Text("Discount %") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_new_prod_discount_input")
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    prodPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("admin_pick_prod_photo_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (newProdImgDataUrl.isBlank()) "Pick Product Photo" else "Change Photo")
                            }
                            if (newProdImgDataUrl.isNotBlank()) {
                                StoreImage(
                                    img = newProdImgDataUrl,
                                    fallbackEmoji = "🛒",
                                    contentDescription = "Selected product photo",
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val priceVal = newProdPrice.toLongOrNull() ?: 0L
                                val discVal = newProdDiscount.toLongOrNull() ?: 0L
                                if (newProdName.isBlank() || priceVal <= 0L) {
                                    onAdminNotice("Enter a valid product name and price.", true)
                                } else {
                                    onAddProduct(
                                        newProdName,
                                        newProdCategory,
                                        priceVal,
                                        discVal.coerceIn(0L, 95L),
                                        newProdImgDataUrl
                                    ) {
                                        newProdName = ""
                                        newProdPrice = ""
                                        newProdDiscount = ""
                                        newProdImgDataUrl = ""
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_add_product_button")
                        ) {
                            Text("+ Add Product to Firebase", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                // 5. MANAGE CATEGORIES
                item {
                    AdminSectionCard(title = "Manage Categories") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = newCatName,
                                onValueChange = { newCatName = it.take(80) },
                                label = { Text("Category Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("admin_new_cat_name_input")
                            )
                            OutlinedTextField(
                                value = newCatEmoji,
                                onValueChange = { newCatEmoji = it.take(6) },
                                label = { Text("Emoji") },
                                placeholder = { Text("🥭") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("admin_new_cat_emoji_input")
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    catPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.testTag("admin_pick_cat_photo_button")
                            ) {
                                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (newCatImgDataUrl.isBlank()) "Category Photo (Optional)" else "Change Photo")
                            }
                            if (newCatImgDataUrl.isNotBlank()) {
                                StoreImage(
                                    img = newCatImgDataUrl,
                                    fallbackEmoji = newCatEmoji.ifBlank { "🛍️" },
                                    contentDescription = "Selected category photo",
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (newCatName.isBlank()) {
                                    onAdminNotice("Please enter a category name.", true)
                                } else {
                                    onAddCategory(
                                        newCatName,
                                        newCatEmoji.ifBlank { "🛍️" },
                                        newCatImgDataUrl
                                    ) {
                                        newCatName = ""
                                        newCatEmoji = ""
                                        newCatImgDataUrl = ""
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Slate900,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_add_category_button")
                        ) {
                            Text("+ Add Category to Firebase", fontWeight = FontWeight.Bold)
                        }

                        HorizontalDivider(color = Slate200)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            categories.forEach { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White)
                                        .border(1.dp, Slate200, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StoreImage(
                                            img = cat.img,
                                            fallbackEmoji = cat.icon,
                                            contentDescription = cat.name,
                                            emojiFontSize = 18,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Slate900
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteCategory(cat.id) },
                                        modifier = Modifier.testTag("admin_delete_cat_${cat.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = stringResource(R.string.cd_delete_item),
                                            tint = Red600
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. MANAGE PRODUCTS (INLINE PRICE EDIT & DELETE)
                item {
                    AdminSectionCard(title = "Manage Products (Firebase Live)") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            products.forEach { prod ->
                                AdminProductManageRow(
                                    product = prod,
                                    onUpdatePrice = { newPrice -> onUpdateProductPrice(prod.id, newPrice) },
                                    onDelete = { onDeleteProduct(prod.id) }
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    bg: Color,
    border: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.85f),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = textColor,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun AdminSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Slate900,
                fontWeight = FontWeight.ExtraBold
            )
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdminOrderCard(
    order: OrderRecord,
    onStatusChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    var statusExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Slate50,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Order #${order.orderCode.ifBlank { order.id.take(6) }}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = order.date,
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate400
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExposedDropdownMenuBox(
                        expanded = statusExpanded,
                        onExpandedChange = { statusExpanded = !statusExpanded }
                    ) {
                        OutlinedTextField(
                            value = order.status,
                            onValueChange = {},
                            readOnly = true,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium,
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .width(136.dp)
                        )
                        ExposedDropdownMenu(
                            expanded = statusExpanded,
                            onDismissRequest = { statusExpanded = false }
                        ) {
                            OrderStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.label) },
                                    onClick = {
                                        statusExpanded = false
                                        onStatusChange(st.label)
                                    }
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = Red600
                        )
                    }
                }
            }

            HorizontalDivider(color = Slate200)

            Text(
                text = "Customer: ${order.customer.name} (${order.customer.phone})",
                style = MaterialTheme.typography.bodySmall,
                color = Slate900,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Address: ${order.customer.house}, ${order.customer.city} - ${order.customer.pincode}",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500
            )
            Text(
                text = "Total Amount: ₹${order.total} (COD)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Slate100),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Items: ${order.items}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate700,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminProductManageRow(
    product: ProductItem,
    onUpdatePrice: (Long) -> Unit,
    onDelete: () -> Unit
) {
    var priceText by remember(product.id, product.price) { mutableStateOf(product.price.toString()) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Slate50)
            .border(1.dp, Slate200, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = product.name,
            style = MaterialTheme.typography.bodySmall,
            color = Slate900,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it.filter(Char::isDigit).take(7) },
            prefix = { Text("₹") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(96.dp)
        )
        IconButton(
            onClick = {
                val parsed = priceText.toLongOrNull()
                if (parsed != null && parsed > 0L) onUpdatePrice(parsed)
            }
        ) {
            Icon(
                imageVector = Icons.Filled.Save,
                contentDescription = "Save price",
                tint = Emerald600
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.cd_delete_item),
                tint = Red600
            )
        }
    }
}
