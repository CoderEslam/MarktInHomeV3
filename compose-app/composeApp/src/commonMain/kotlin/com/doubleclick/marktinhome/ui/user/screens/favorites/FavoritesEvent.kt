package com.doubleclick.marktinhome.ui.user.screens.favorites

sealed interface FavoritesEvent {
    data object Retry : FavoritesEvent
    data object Refresh : FavoritesEvent
    data class Remove(val productId: Long) : FavoritesEvent
    data object ClearMessage : FavoritesEvent
}
