package com.doubleclick.domain.model.cart

import com.doubleclick.domain.model.catalog.ProductSummary
import kotlinx.serialization.Serializable

/** The signed-in user's cart: [total] is the sum of the [CartItem.lineTotal]s, [count] the number of units. */
@Serializable
data class Cart(
    val items: List<CartItem> = emptyList(),
    val total: Double = 0.0,
    val count: Int = 0
)

@Serializable
data class CartItem(
    val id: Long = 0,
    val product: ProductSummary = ProductSummary(),
    val quantity: Int = 1,
    val color: String? = null,
    val size: String? = null,
    val lineTotal: Double = 0.0
)
