package com.doubleclick.domain.model.order

import kotlinx.serialization.Serializable

/** A line of an [Order]: the name, price and options are copied when the order is placed. */
@Serializable
data class OrderItem(
    val productId: Long = 0,
    val name: String = "",
    val imageUrl: String? = null,
    val quantity: Int = 1,
    val unitPrice: Double = 0.0,
    val color: String? = null,
    val size: String? = null,
    val lineTotal: Double = 0.0
)
