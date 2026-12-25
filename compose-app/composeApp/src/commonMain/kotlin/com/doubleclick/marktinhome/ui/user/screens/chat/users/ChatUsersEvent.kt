package com.doubleclick.marktinhome.ui.user.screens.chat.users

sealed interface ChatUsersEvent {
    data class QueryChange(val query: String) : ChatUsersEvent
    data object Clear : ChatUsersEvent

    /** Appends the next page (also retries a failed next page). */
    data object LoadMore : ChatUsersEvent
    data object Retry : ChatUsersEvent
}
