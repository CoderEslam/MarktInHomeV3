package com.doubleclick.domain.model.order

/** What the seller's list shows: one status, or every status when [status] is null. */
data class IncomingQuery(val status: OrderStatus? = OrderStatus.PENDING)
