package com.doubleclick.marktinhome.ui.user.screens.orders

sealed interface MyOrdersEvent {
    /** Appends the next page (also retries a failed next page). */
    data object LoadMore : MyOrdersEvent
    data object Retry : MyOrdersEvent
    data object Refresh : MyOrdersEvent
    data object ClearMessage : MyOrdersEvent
}
