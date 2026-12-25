package com.doubleclick.marktinhome.ui.user.screens.search

data class SearchState(
    val query: String = "",
    /** Optional: when the home cannot be loaded the chips are simply absent. */
    val recentSearches: List<String> = emptyList()
)
