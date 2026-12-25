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
) {
    companion object {
        /** Stand-in content for the loading skeleton (Glint turns it into grey shapes). */
        val Sample = ProductDetail(
            id = -1,
            name = "Product name goes here",
            descriptionHtml = "A short description of the product with a few lines of text.",
            price = 99.0,
            lastPrice = 120.0,
            discount = 18.0,
            colors = listOf(ColorOption("Red"), ColorOption("Blue")),
            sizes = listOf("S", "M", "L"),
            trademark = Trademark(-1, "Brand"),
            seller = UserRef(-1, "Seller"),
            avgRating = 4.0,
            ratingCount = 12
        )
    }
}
