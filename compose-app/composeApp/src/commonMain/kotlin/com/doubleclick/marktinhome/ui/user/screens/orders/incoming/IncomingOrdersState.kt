package com.doubleclick.marktinhome.ui.user.screens.orders.incoming

import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.marktinhome.ui.user.screens.orders.PendingDecision

data class IncomingOrdersState(
    /** The filter chip that is on; null means every status. */
    val status: OrderStatus? = OrderStatus.PENDING,
    val items: List<Order> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String = "",
    val loadMoreError: String = "",
    /** Waiting for the seller's yes in the dialog. */
    val pendingDecision: PendingDecision? = null,
    /** An accept or cancel request is running. */
    val isDeciding: Boolean = false,
    val message: String = ""
) {
    val hasMore: Boolean get() = page in 1 until lastPage
    val showSkeleton: Boolean get() = isLoading && items.isEmpty()
    val isRefreshing: Boolean get() = isLoading && items.isNotEmpty()
}
