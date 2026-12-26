package com.doubleclick.marktinhome.ui.user.screens.groups.list

import com.doubleclick.domain.model.group.GroupSummary

data class GroupsState(
    val items: List<GroupSummary> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    /** The first page failed and there is nothing to show: the full error view. */
    val error: String = "",
    /** The next page failed: rows stay, the footer offers a retry. */
    val loadMoreError: String = "",
    /** The search text as typed; the list follows it after a short pause. */
    val query: String = "",
    /** A failed refresh over rows already shown. */
    val message: String = "",
    /** A first answer came (rows or an error): later loads, a search, show the spinner, not the skeleton. */
    val loaded: Boolean = false
) {
    val hasMore: Boolean get() = page in 1 until lastPage

    /** The very first page is loading. */
    val showSkeleton: Boolean get() = isLoading && items.isEmpty() && !loaded

    /** Rows are on screen while page 1 loads again (pull to refresh). */
    val isRefreshing: Boolean get() = isLoading && items.isNotEmpty()
}
