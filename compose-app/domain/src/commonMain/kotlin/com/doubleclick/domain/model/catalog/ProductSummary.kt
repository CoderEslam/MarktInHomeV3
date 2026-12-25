package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

/** [price] is the selling price, [lastPrice] the original one (shown struck through), [discount] a percent. */
@Serializable
data class ProductSummary(
    val id: Long = 0,
    val name: String = "",
    val price: Double = 0.0,
    val lastPrice: Double = 0.0,
    val discount: Double = 0.0,
    val imageUrl: String? = null,
    val avgRating: Double = 0.0,
    val ratingCount: Int = 0,
    val condition: String = ""
)
