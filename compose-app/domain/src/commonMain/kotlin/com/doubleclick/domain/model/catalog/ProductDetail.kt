package com.doubleclick.domain.model.catalog

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

@Serializable
data class ProductDetail(
    val id: Long = 0,
    val name: String = "",
    val descriptionHtml: String? = null,
    val price: Double = 0.0,
    val lastPrice: Double = 0.0,
    val discount: Double = 0.0,
    val condition: String = "",
    val images: List<String> = emptyList(),
    val colors: List<ColorOption> = emptyList(),
    val sizes: List<String> = emptyList(),
    val keywords: String? = null,
    val trademark: Trademark? = null,
    val parentCategory: NamedRef = NamedRef(),
    val childCategory: NamedRef = NamedRef(),
    val seller: UserRef = UserRef(),
    val avgRating: Double = 0.0,
    val ratingCount: Int = 0,
    val myRating: Int? = null,
    val isFavorite: Boolean = false,
    val shareUrl: String = ""
)
