package com.doubleclick.marktinhome.ui.user.screens.product

sealed interface ProductEvent {
    data object Retry : ProductEvent
    data object ToggleFavorite : ProductEvent
    data class Rate(val stars: Int) : ProductEvent

    /** Choosing the selected chip again clears it. */
    data class SelectColor(val name: String) : ProductEvent
    data class SelectSize(val size: String) : ProductEvent
    data object Increase : ProductEvent
    data object Decrease : ProductEvent
    data object AddToCart : ProductEvent
    data object ClearMessage : ProductEvent

    /** My own product: Delete in the top bar asks first. */
    data object AskDelete : ProductEvent
    data object ConfirmDelete : ProductEvent
    data object DismissDelete : ProductEvent
}
