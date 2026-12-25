package com.doubleclick.marktinhome.ui.user.screens.chat.conversations

sealed interface ConversationsEvent {
    /** Appends the next page (also retries a failed next page). */
    data object LoadMore : ConversationsEvent
    data object Retry : ConversationsEvent
    data object Refresh : ConversationsEvent
    data object ClearMessage : ConversationsEvent
}
