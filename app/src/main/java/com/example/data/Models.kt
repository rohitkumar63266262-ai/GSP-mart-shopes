package com.example.data

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToLong

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OrderStatus(val label: String) {
    PENDING("Pending"),
    PACKED("Packed"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Immutable
@Keep
@IgnoreExtraProperties
data class CustomerAddress(
    val name: String = "",
    val phone: String = "",
    val house: String = "",
    val city: String = "",
    val pincode: String = ""
) {
    fun isComplete(): Boolean =
        name.isNotBlank() &&
            phone.matches(Regex("^[0-9]{10}$")) &&
            house.isNotBlank() &&
            city.isNotBlank() &&
            pincode.matches(Regex("^[0-9]{6}$"))

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(100),
        "phone" to phone.trim(),
        "house" to house.trim().take(200),
        "city" to city.trim().take(100),
        "pincode" to pincode.trim()
    )
}

@Immutable
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val house: String = "",
    val city: String = "",
    val pincode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAddress(): CustomerAddress = CustomerAddress(
        name = name,
        phone = phone,
        house = house,
        city = city,
        pincode = pincode
    )
}

@Immutable
@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "",
    val brandName: String = "GSP MART",
    val deliveryFee: Long = 30L,
    val primaryColorHex: String = "#1769D2",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val icon: String = "🛍️",
    val img: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Immutable
@Keep
@IgnoreExtraProperties
data class ProductItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val category: String = "General",
    val price: Long = 0L,
    val discount: Long = 0L,
    val img: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val finalPrice: Long
        get() = if (discount > 0L) {
            (price - (price * discount / 100.0)).roundToLong().coerceAtLeast(1L)
        } else {
            price
        }

    val savingsAmount: Long
        get() = (price - finalPrice).coerceAtLeast(0L)
}

@Immutable
@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val customer: CustomerAddress = CustomerAddress(),
    val items: String = "",
    val total: Long = 0L,
    val status: String = OrderStatus.PENDING.label,
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: OrderStatus
        get() = OrderStatus.fromRaw(status)
}

@Immutable
data class CartItem(
    val product: ProductItem,
    val qty: Int
) {
    val lineTotal: Long
        get() = product.finalPrice * qty

    val lineSavings: Long
        get() = product.savingsAmount * qty
}

object DefaultCatalog {
    val categories: List<CategoryItem> = listOf(
        CategoryItem(id = "default_c1", name = "Rice & Atta", icon = "🌾", img = "", active = true),
        CategoryItem(id = "default_c2", name = "Dal & Pulses", icon = "🫘", img = "", active = true),
        CategoryItem(id = "default_c3", name = "Dairy & Ghee", icon = "🥛", img = "", active = true),
        CategoryItem(id = "default_c4", name = "Snacks & Sweets", icon = "🍪", img = "", active = true)
    )

    val products: List<ProductItem> = listOf(
        ProductItem(
            id = "default_p1",
            name = "Aashirvaad Shudh Chakki Atta (10kg)",
            category = "Rice & Atta",
            price = 465L,
            discount = 15L,
            img = "",
            active = true
        ),
        ProductItem(
            id = "default_p2",
            name = "Amul Pure Cow Desi Ghee (1L)",
            category = "Dairy & Ghee",
            price = 615L,
            discount = 10L,
            img = "",
            active = true
        )
    )
}
