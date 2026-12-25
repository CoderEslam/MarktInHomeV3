package com.doubleclick.marktinhome.ui.user.screens.orders

import com.doubleclick.domain.model.order.Order

data class MyOrdersState(
    val items: List<Order> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String = "",
    val loadMoreError: String = "",
    val message: String = ""
) {
    val hasMore: Boolean get() = page in 1 until lastPage

    /** The first page is loading and there is nothing to show yet. */
    val showSkeleton: Boolean get() = isLoading && items.isEmpty()

    /** Rows are on screen while page 1 loads again (pull to refresh). */
    val isRefreshing: Boolean get() = isLoading && items.isNotEmpty()
}
