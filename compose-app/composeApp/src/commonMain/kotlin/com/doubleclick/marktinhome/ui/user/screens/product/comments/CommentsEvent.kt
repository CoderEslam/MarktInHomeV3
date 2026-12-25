package com.doubleclick.marktinhome.ui.user.screens.product.comments

sealed interface CommentsEvent {
    data object LoadMore : CommentsEvent
    data object Retry : CommentsEvent
    data class BodyChanged(val body: String) : CommentsEvent
    data object Send : CommentsEvent
    data object ClearMessage : CommentsEvent
}
