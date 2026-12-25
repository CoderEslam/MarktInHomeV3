package com.doubleclick.marktinhome.ui.user.screens.favorites

sealed interface FavoritesEvent {
    data object Retry : FavoritesEvent
    data object Refresh : FavoritesEvent

    /** The screen is visible again (e.g. back from a product page): reload quietly. */
    data object Resume : FavoritesEvent
    data class Remove(val productId: Long) : FavoritesEvent
    data object ClearMessage : FavoritesEvent
}
