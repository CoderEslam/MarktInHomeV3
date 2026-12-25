package com.doubleclick.marktinhome.ui.user.screens.orders.incoming

import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderAction

sealed interface IncomingOrdersEvent {
    /** A status chip; null is "All". */
    data class SelectStatus(val status: OrderStatus?) : IncomingOrdersEvent
    data object LoadMore : IncomingOrdersEvent
    data object Retry : IncomingOrdersEvent
    data object Refresh : IncomingOrdersEvent

    /** Accept or cancel was tapped on a row: opens the confirmation dialog. */
    data class Decide(val orderId: Long, val action: OrderAction) : IncomingOrdersEvent
    data object ConfirmDecision : IncomingOrdersEvent
    data object DismissDecision : IncomingOrdersEvent
    data object ClearMessage : IncomingOrdersEvent
}
