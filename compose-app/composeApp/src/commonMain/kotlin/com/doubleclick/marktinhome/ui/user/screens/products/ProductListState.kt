package com.doubleclick.marktinhome.ui.user.screens.products

import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.domain.model.catalog.ProductSummary

data class ProductListState(
    val items: List<ProductSummary> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    /** True from the start: Glint's AutoSkeleton only draws when loading from its first composition. */
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    /** The first page failed and there is nothing to show: the full error view. */
    val error: String = "",
    /** The next page failed: rows stay, the footer offers a retry. */
    val loadMoreError: String = "",
    /** A refresh failed over rows already shown: a snackbar. */
    val message: String = "",
    val sort: ProductSort = ProductSort.NEWEST
) {
    val hasMore: Boolean get() = page in 1 until lastPage

    /** Nothing to show yet: the skeleton is drawn (a refresh over rows shows only the spinner). */
    val showSkeleton: Boolean get() = isLoading && items.isEmpty()
}
