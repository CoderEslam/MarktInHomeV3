package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

/** A row of "My products" (backend `MyProductDto`). */
@Serializable
data class MyProduct(
    val id: Long = 0,
    val name: String = "",
    val price: Double = 0.0,
    val lastPrice: Double = 0.0,
    val discount: Double = 0.0,
    val imageUrl: String? = null,
    val condition: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
)
