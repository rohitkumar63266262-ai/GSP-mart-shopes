package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.CartItem
import com.example.data.CategoryItem
import com.example.data.CustomerAddress
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.ProductItem
import com.example.data.UiState
import com.example.ui.StoreUiFeedback
import com.example.ui.StoreViewModel
import com.example.ui.components.CategoryFullCard
import com.example.ui.components.CategoryGridTile
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.ProductCard
import com.example.ui.components.PromoHeroBanner
import com.example.ui.components.StoreImage
import com.example.ui.theme.BorderLight
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.Emerald200
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Ink400
import com.example.ui.theme.Ink500
import com.example.ui.theme.Ink700
import com.example.ui.theme.Ink950
import com.example.ui.theme.Red200
import com.example.ui.theme.Red50
import com.example.ui.theme.Red600
import com.example.ui.theme.Red700
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalBlueBorder
import com.example.ui.theme.RoyalBlueDark
import com.example.ui.theme.RoyalBlueDeep
import com.example.ui.theme.RoyalBlueTint
import com.example.ui.theme.SunshineYellow
import com.example.ui.theme.SunshineYellowBorder
import com.example.ui.theme.SunshineYellowTint
import com.example.ui.theme.SurfaceMuted

@Composable
fun HomeTabContent(
    brandName: String,
    categories: List<CategoryItem>,
    products: List<ProductItem>,
    cartQtyByProductId: Map<String, Int>,
    selectedCategory: String,
    searchQuery: String,
    isSecretCodeActive: Boolean,
    catalogError: String?,
    hasFloatingCartBar: Boolean,
    onViewAllCategories: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onClearCategoryFilter: () -> Unit,
    onAddToCart: (ProductItem) -> Unit,
    onChangeCartQty: (String, Int) -> Unit,
    onBuyNow: (ProductItem) -> Unit
) {
    val visibleProducts = remember(products, selectedCategory, searchQuery, isSecretCodeActive) {
        val byCategory = if (selectedCategory == StoreViewModel.CATEGORY_ALL) {
            products
        } else {
            products.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
        val query = searchQuery.trim()
        if (query.isEmpty() || isSecretCodeActive) {
            byCategory
        } else {
            byCategory.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
            }
        }
    }

    val productRows = remember(visibleProducts) { visibleProducts.chunked(2) }
    val bottomExtra = if (hasFloatingCartBar) 84.dp else 16.dp

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = bottomExtra),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        item(key = "hero_banner", contentType = "banner") {
            PromoHeroBanner(brandName = brandName)
        }

        if (catalogError != null) {
            item(key = "catalog_error", contentType = "error") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Red50,
                    border = BorderStroke(1.dp, Red200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = catalogError,
                        style = MaterialTheme.typography.bodySmall,
                        color = Red700,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Smooth Horizontal Quick-Commerce Category Strip (Blinkit / Zepto style)
        item(key = "categories_strip", contentType = "categories") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Shop by Category",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink950,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TextButton(
                        onClick = onViewAllCategories,
                        modifier = Modifier.testTag("home_view_all_categories")
                    ) {
                        Text(
                            text = "See All ›",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = categories,
                        key = { it.id },
                        contentType = { "cat_tile" }
                    ) { cat ->
                        CategoryGridTile(
                            category = cat,
                            isSelected = selectedCategory.equals(cat.name, ignoreCase = true),
                            onClick = { onSelectCategory(cat.name) },
                            modifier = Modifier.width(86.dp)
                        )
                    }
                }
            }
        }

        // Products Header Row
        item(key = "products_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (selectedCategory == StoreViewModel.CATEGORY_ALL) {
                            "Trending Groceries"
                        } else {
                            selectedCategory
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink950,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = RoyalBlueTint
                    ) {
                        Text(
                            text = "${visibleProducts.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (selectedCategory != StoreViewModel.CATEGORY_ALL) {
                    TextButton(
                        onClick = onClearCategoryFilter,
                        modifier = Modifier.testTag("clear_category_filter_button")
                    ) {
                        Text(
                            text = "Show All",
                            style = MaterialTheme.typography.labelLarge,
                            color = Red600,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        if (visibleProducts.isEmpty()) {
            item(key = "empty_products", contentType = "empty") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, BorderLight),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = null,
                            tint = Ink400,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No matching products found",
                            style = MaterialTheme.typography.titleSmall,
                            color = Ink700,
                            fontWeight = FontWeight.Bold
                        )
                        if (selectedCategory != StoreViewModel.CATEGORY_ALL) {
                            OutlinedButton(
                                onClick = onClearCategoryFilter,
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Text("Show All Products", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(
                items = productRows,
                key = { pair -> pair.joinToString("_") { it.id } },
                contentType = { "product_row" }
            ) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { product ->
                        val qty = cartQtyByProductId[product.id] ?: 0
                        ProductCard(
                            product = product,
                            qtyInCart = qty,
                            onAddToCart = { onAddToCart(product) },
                            onChangeQty = { delta -> onChangeCartQty(product.id, delta) },
                            onBuyNow = { onBuyNow(product) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun CategoriesTabContent(
    categories: List<CategoryItem>,
    productCountByCategory: Map<String, Int>,
    hasFloatingCartBar: Boolean,
    onSelectCategory: (String) -> Unit
) {
    val rows = remember(categories) { categories.chunked(2) }
    val bottomExtra = if (hasFloatingCartBar) 84.dp else 16.dp

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomExtra),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
    ) {
        item(key = "categories_title", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "All Store Categories",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Ink950,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Tap any category to shop fresh products instantly",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink500
                )
            }
        }

        items(
            items = rows,
            key = { pair -> pair.joinToString("_") { it.id } },
            contentType = { "cat_row" }
        ) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { category ->
                    val count = productCountByCategory[category.name.lowercase()] ?: 0
                    CategoryFullCard(
                        category = category,
                        itemCount = count,
                        onClick = { onSelectCategory(category.name) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun CartTabContent(
    cartItems: List<CartItem>,
    cartSubtotal: Long,
    cartSavings: Long,
    address: CustomerAddress?,
    deliveryFeeConfig: Long,
    isPlacingOrder: Boolean,
    orderFeedback: StoreUiFeedback?,
    onChangeQty: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onEditAddress: () -> Unit,
    onPlaceOrder: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val deliveryFee = if (cartItems.isNotEmpty()) deliveryFeeConfig else 0L
    val total = cartSubtotal + deliveryFee

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        // Quick-Commerce Express ETA Banner
        if (cartItems.isNotEmpty()) {
            item(key = "cart_eta_banner", contentType = "banner") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RoyalBlueTint,
                    border = BorderStroke(1.dp, RoyalBlueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = SunshineYellow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Express Home Delivery Ready",
                                style = MaterialTheme.typography.titleSmall,
                                color = Ink950,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Cash on Delivery • Fresh items packed on order",
                                style = MaterialTheme.typography.bodySmall,
                                color = Ink500
                            )
                        }
                    }
                }
            }
        }

        // Main Cart Items Card
        item(key = "cart_items_card", contentType = "cart_items") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BorderLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "My Shopping Cart",
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink950,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Emerald50,
                            border = BorderStroke(1.dp, Emerald200)
                        ) {
                            Text(
                                text = "COD Available",
                                style = MaterialTheme.typography.labelMedium,
                                color = Emerald700,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = SurfaceMuted)

                    if (cartItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(RoyalBlueTint),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingBag,
                                    contentDescription = null,
                                    tint = primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Your cart is empty",
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink950,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Add fresh groceries from Home to checkout instantly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Ink500,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cartItems.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CanvasWhite,
                                    border = BorderStroke(1.dp, BorderLight),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StoreImage(
                                            img = item.product.img,
                                            fallbackEmoji = "🛒",
                                            contentDescription = item.product.name,
                                            emojiFontSize = 22,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = item.product.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Ink950,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "₹${item.product.finalPrice} × ${item.qty} = ₹${item.lineTotal}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = primary,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = primary
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = { onChangeQty(item.product.id, -1) },
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .testTag("cart_dec_${item.product.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Remove,
                                                            contentDescription = stringResource(R.string.cd_decrease_qty),
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = item.qty.toString(),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 4.dp)
                                                    )
                                                    IconButton(
                                                        onClick = { onChangeQty(item.product.id, 1) },
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .testTag("cart_inc_${item.product.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Add,
                                                            contentDescription = stringResource(R.string.cd_increase_qty),
                                                            tint = Color.White,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(
                                                onClick = { onRemoveItem(item.product.id) },
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("cart_remove_${item.product.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = stringResource(R.string.cd_remove_item),
                                                    tint = Red600
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Delivery Details Card
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CanvasWhite,
                        border = BorderStroke(1.dp, BorderLight),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalShipping,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Delivery Address",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Ink950,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                TextButton(
                                    onClick = onEditAddress,
                                    modifier = Modifier.testTag("cart_change_address_button")
                                ) {
                                    Text(
                                        text = "Change",
                                        color = primary,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (address != null && address.isComplete()) {
                                Text(
                                    text = "${address.name}  •  ${address.phone}\n${address.house}, ${address.city} - ${address.pincode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink700,
                                    fontWeight = FontWeight.Medium
                                )
                            } else {
                                Text(
                                    text = "No address saved yet. Tap \"Change\" to add your delivery details.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink500
                                )
                            }
                        }
                    }

                    // Savings Pill Banner
                    if (cartSavings > 0L) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Emerald50,
                            border = BorderStroke(1.dp, Emerald200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocalOffer,
                                    contentDescription = null,
                                    tint = Emerald700,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Awesome! You are saving ₹$cartSavings on this order.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Emerald700,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Bill Summary
                    HorizontalDivider(color = SurfaceMuted)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Items Total", style = MaterialTheme.typography.bodyMedium, color = Ink500)
                            Text("₹$cartSubtotal", style = MaterialTheme.typography.bodyMedium, color = Ink950, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Delivery Charge", style = MaterialTheme.typography.bodyMedium, color = Ink500)
                            Text(
                                text = if (deliveryFee == 0L) "FREE" else "₹$deliveryFee",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (deliveryFee == 0L) Emerald700 else Ink950,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        HorizontalDivider(color = SurfaceMuted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Grand Total",
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink950,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "₹$total",
                                style = MaterialTheme.typography.headlineSmall,
                                color = primary,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    if (orderFeedback != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (orderFeedback.isError) Red50 else Emerald50,
                            border = BorderStroke(1.dp, if (orderFeedback.isError) Red200 else Emerald200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = orderFeedback.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (orderFeedback.isError) Red700 else Emerald700,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onPlaceOrder,
                        enabled = !isPlacingOrder,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SunshineYellow,
                            contentColor = Ink950,
                            disabledContainerColor = SunshineYellow.copy(alpha = 0.6f)
                        ),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("place_order_button")
                    ) {
                        if (isPlacingOrder) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = Ink950
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Placing Order…", fontWeight = FontWeight.ExtraBold)
                        } else {
                            Text(
                                text = stringResource(R.string.btn_place_order),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AccountTabContent(
    brandName: String,
    userName: String?,
    userEmail: String?,
    isVerifiedAdmin: Boolean,
    ordersState: UiState<List<OrderRecord>>,
    onEditAddress: () -> Unit,
    onOpenSupport: () -> Unit,
    onCancelPendingOrder: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        // Profile & Store Card
        item(key = "account_profile_card", contentType = "profile") {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, BorderLight),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Crisp Royal Blue Profile Hero Strip
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.horizontalGradient(listOf(RoyalBlueDeep, RoyalBlue))
                            )
                            .padding(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(SunshineYellow),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (userName?.take(2) ?: "GK").uppercase(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink950,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = userName?.takeIf { it.isNotBlank() } ?: "$brandName Official",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = userEmail ?: "$brandName • Firebase Live",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            if (isVerifiedAdmin) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = SunshineYellow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Store Admin Account Verified",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SunshineYellow,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    AccountActionRow(
                        icon = Icons.Filled.LocationOn,
                        title = "My Delivery Address & Mobile Number",
                        actionLabel = "Edit",
                        onClick = onEditAddress,
                        testTag = "account_edit_address_row"
                    )

                    AccountActionRow(
                        icon = Icons.Filled.SupportAgent,
                        title = stringResource(R.string.support_title),
                        actionLabel = "Contact",
                        onClick = onOpenSupport,
                        testTag = "account_support_row"
                    )

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Red200),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Red50,
                            contentColor = Red700
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_sign_out),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // My Orders History Header
        item(key = "orders_header", contentType = "header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "My Orders",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink950,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> {
                item(key = "orders_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = primary)
                    }
                }
            }
            is UiState.Error -> {
                item(key = "orders_error") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Red50,
                        border = BorderStroke(1.dp, Red200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = ordersState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Red700,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val orders = ordersState.data
                if (orders.isEmpty()) {
                    item(key = "orders_empty") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, BorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "You haven't placed any orders yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Ink500,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(
                        items = orders,
                        key = { it.id },
                        contentType = { "order_card" }
                    ) { order ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, BorderLight),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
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
                                            color = Ink950,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = order.date,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Ink400
                                        )
                                    }
                                    OrderStatusChip(status = order.parsedStatus)
                                }
                                Text(
                                    text = order.items,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Ink700
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Total: ₹${order.total} (COD)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = primary,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    if (order.parsedStatus == OrderStatus.PENDING) {
                                        TextButton(
                                            onClick = { onCancelPendingOrder(order.id) },
                                            modifier = Modifier.testTag("cancel_order_${order.id}")
                                        ) {
                                            Text("Cancel Order", color = Red600, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    actionLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CanvasWhite,
        border = BorderStroke(1.dp, BorderLight),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(RoyalBlueTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Ink950,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = primary,
                    fontWeight = FontWeight.ExtraBold
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AddressDialog(
    initialAddress: CustomerAddress?,
    onDismiss: () -> Unit,
    onSave: (CustomerAddress) -> Unit
) {
    var name by remember(initialAddress) { mutableStateOf(initialAddress?.name.orEmpty()) }
    var phone by remember(initialAddress) { mutableStateOf(initialAddress?.phone.orEmpty()) }
    var house by remember(initialAddress) { mutableStateOf(initialAddress?.house.orEmpty()) }
    var city by remember(initialAddress) { mutableStateOf(initialAddress?.city.orEmpty()) }
    var pincode by remember(initialAddress) { mutableStateOf(initialAddress?.pincode.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, BorderLight),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Delivery Details (5 Fields)",
                        style = MaterialTheme.typography.titleLarge,
                        color = Ink950,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_dialog)
                        )
                    }
                }

                HorizontalDivider(color = SurfaceMuted)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("1. Full Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("address_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter(Char::isDigit).take(10) },
                    label = { Text("2. Mobile Number (10 Digits) *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("address_phone_input")
                )

                OutlinedTextField(
                    value = house,
                    onValueChange = { house = it.take(200) },
                    label = { Text("3. House No / Mohalla / Village *") },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("address_house_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it.take(100) },
                        label = { Text("4. City *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("address_city_input")
                    )
                    OutlinedTextField(
                        value = pincode,
                        onValueChange = { pincode = it.filter(Char::isDigit).take(6) },
                        label = { Text("5. Pin Code *") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("address_pincode_input")
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Red600,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = {
                        val candidate = CustomerAddress(
                            name = name.trim(),
                            phone = phone.trim(),
                            house = house.trim(),
                            city = city.trim(),
                            pincode = pincode.trim()
                        )
                        when {
                            candidate.name.isBlank() -> validationError = "Please enter your full name."
                            !candidate.phone.matches(Regex("^[0-9]{10}$")) ->
                                validationError = "Please enter a valid 10-digit mobile number."
                            candidate.house.isBlank() -> validationError = "Please enter your house / mohalla / village."
                            candidate.city.isBlank() -> validationError = "Please enter your city."
                            !candidate.pincode.matches(Regex("^[0-9]{6}$")) ->
                                validationError = "Please enter a valid 6-digit pin code."
                            else -> {
                                validationError = null
                                onSave(candidate)
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_address_button")
                ) {
                    Text("Save Delivery Details", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun CustomerSupportDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val supportPhone = stringResource(R.string.support_phone)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        icon = {
            Icon(
                imageVector = Icons.Filled.SupportAgent,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(stringResource(R.string.support_title), fontWeight = FontWeight.ExtraBold, color = Ink950) },
        text = { Text(stringResource(R.string.support_subtitle), color = Ink700) },
        confirmButton = {
            Button(
                onClick = {
                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+919234471293"))
                    context.startActivity(dialIntent)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("call_support_button")
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Call $supportPhone", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = Ink500, fontWeight = FontWeight.Bold)
            }
        }
    )
}
