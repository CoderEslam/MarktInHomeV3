package com.doubleclick.marktinhome.ui.user.screens.cart

sealed interface CartEvent {
    data object Retry : CartEvent

    /** Pull-to-refresh: reloads the cart without the full-screen skeleton. */
    data object Refresh : CartEvent

    /** The screen appeared again (e.g. back from checkout): reloads quietly once the first load has answered. */
    data object Resume : CartEvent
    data class Increase(val itemId: Long) : CartEvent
    data class Decrease(val itemId: Long) : CartEvent
    data class Remove(val itemId: Long) : CartEvent
    data object ClearMessage : CartEvent
}
