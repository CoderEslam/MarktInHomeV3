package com.doubleclick.marktinhome.ui.user.screens.orders.details

import com.doubleclick.marktinhome.ui.user.screens.orders.OrderAction

sealed interface OrderDetailsEvent {
    data class Decide(val action: OrderAction) : OrderDetailsEvent
    data object ConfirmDecision : OrderDetailsEvent
    data object DismissDecision : OrderDetailsEvent
    data object ClearMessage : OrderDetailsEvent
}
