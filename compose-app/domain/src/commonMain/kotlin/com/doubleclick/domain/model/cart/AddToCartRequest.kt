package com.doubleclick.domain.model.cart

import kotlinx.serialization.Serializable

/** `POST cart`: [quantity] is 1..99; [color]/[size] are sent only for products that offer them. */
@Serializable
data class AddToCartRequest(
    val productId: Long,
    val quantity: Int = 1,
    val color: String? = null,
    val size: String? = null
)
