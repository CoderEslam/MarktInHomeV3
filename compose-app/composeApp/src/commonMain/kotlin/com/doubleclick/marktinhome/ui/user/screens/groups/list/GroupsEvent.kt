package com.doubleclick.marktinhome.ui.user.screens.groups.list

sealed interface GroupsEvent {
    /** Appends the next page (also retries a failed next page). */
    data object LoadMore : GroupsEvent
    data object Retry : GroupsEvent
    data object Refresh : GroupsEvent
    data class QueryChanged(val text: String) : GroupsEvent
    data object ClearMessage : GroupsEvent
}
