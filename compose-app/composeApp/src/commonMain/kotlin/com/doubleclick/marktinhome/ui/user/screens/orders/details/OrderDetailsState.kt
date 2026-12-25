package com.doubleclick.marktinhome.ui.user.screens.orders.details

import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderAction

data class OrderDetailsState(
    val order: Order = Order(),
    /** Opened from the seller's list: Accept / Cancel are offered while the order is pending. */
    val asSeller: Boolean = false,
    /** The seller was told (409) that someone decided first. */
    val alreadyHandled: Boolean = false,
    /** Waiting for the seller's yes in the dialog. */
    val pendingAction: OrderAction? = null,
    val isDeciding: Boolean = false,
    val message: String = ""
) {
    val canDecide: Boolean
        get() = asSeller && !alreadyHandled && order.orderStatus == OrderStatus.PENDING
}
