package com.doubleclick.marktinhome.ui.user.screens.search

sealed interface SearchEvent {
    data class QueryChange(val query: String) : SearchEvent
    data object Clear : SearchEvent
}
