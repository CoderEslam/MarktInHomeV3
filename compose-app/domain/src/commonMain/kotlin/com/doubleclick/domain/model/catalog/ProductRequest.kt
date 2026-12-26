package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

/** The body of `POST products` and `PUT products/{id}` (backend `ProductRequest`). [condition] is NEW or USED. */
@Serializable
data class ProductRequest(
    val name: String = "",
    val descriptionHtml: String? = null,
    val price: Double = 0.0,
    val lastPrice: Double? = null,
    val condition: String = "NEW",
    val childCategoryId: Long = 0,
    val trademarkId: Long? = null,
    val images: List<String> = emptyList(),
    val colors: List<ColorRequest> = emptyList(),
    val sizes: List<String> = emptyList(),
    val keywords: String? = null
)
