package com.doubleclick.domain.model.catalog

enum class ProductSort(val apiValue: String) {
    NEWEST("newest"), TOP_DEALS("top_deals"), PRICE_ASC("price_asc"), PRICE_DESC("price_desc")
}

data class ProductQuery(
    val query: String? = null,
    val parentCategoryId: Long? = null,
    val childCategoryId: Long? = null,
    val trademarkId: Long? = null,
    val sort: ProductSort = ProductSort.NEWEST
)
