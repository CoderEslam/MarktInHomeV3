package com.doubleclick.domain.model.catalog

import kotlinx.serialization.Serializable

@Serializable
data class Home(
    val categories: List<ParentCategory> = emptyList(),
    val ads: List<Ad> = emptyList(),
    val topDeals: List<ProductSummary> = emptyList(),
    val trademarks: List<Trademark> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val sections: List<HomeSection> = emptyList()
) {
    companion object {
        private val sampleProducts = List(4) {
            ProductSummary(
                id = -(it + 1L), name = "Product name here", price = 99.0, lastPrice = 129.0,
                discount = 23.0, avgRating = 4.5, ratingCount = 12, condition = "NEW"
            )
        }

        /** Placeholder shown under the skeleton while the real home loads. Ids are negative: no real row has one, and the screen disables every action while these show. */
        val Sample = Home(
            categories = List(5) { ParentCategory(id = -(it + 1L), name = "Category") },
            ads = listOf(Ad(id = -1, text = "Special offer")),
            topDeals = sampleProducts,
            trademarks = List(5) { Trademark(id = -(it + 1L), name = "Brand") },
            recentSearches = listOf("phone", "shoes", "watch"),
            sections = listOf(
                HomeSection(NamedRef(-1, "Category"), sampleProducts),
                HomeSection(NamedRef(-2, "Category"), sampleProducts)
            )
        )
    }
}
