package com.doubleclick.marktinhome.ui.user.screens.groups.list

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.model.group.GroupSummary
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.GroupsPager
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Every group, one page at a time (see [GroupsPager]), searched by name as the user types (after a
 * [SEARCH_DEBOUNCE_MS] pause, so each key press is not a request); an empty search lists them all.
 */
class GroupsViewModel(
    groupUseCase: GroupUseCase
) : BaseViewModel<GroupsState, GroupsEvent>(GroupsState()) {

    private val pager = GroupsPager(groupUseCase)
    private var loadJob: Job? = null
    private var started = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load(debounced = false)
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> onPage(paged) }
        }
        // A group created or renamed elsewhere, or a post added or deleted (the rows show post counts):
        // the list shows it when the user comes back. An edited post changes nothing here.
        screenModelScope.launch {
            GroupUpdates.changes.collect { change ->
                val shown = when (change) {
                    is GroupUpdates.Change.Created, is GroupUpdates.Change.Edited -> true
                    is GroupUpdates.Change.PostSaved -> change.isNew
                    is GroupUpdates.Change.PostGone -> true
                    is GroupUpdates.Change.PostChanged -> false
                }
                if (shown) load(debounced = false, keepVisibleItems = true)
            }
        }
    }

    override fun onEvent(event: GroupsEvent) {
        when (event) {
            is GroupsEvent.QueryChanged -> search(event.text)
            GroupsEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            GroupsEvent.Retry -> load(debounced = false)
            GroupsEvent.Refresh -> load(debounced = false, keepVisibleItems = true)
            GroupsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun search(text: String) {
        if (text == currentState.query) return
        updateState { it.copy(query = text) }
        load(debounced = true)
    }

    /** Page 1 of the search as typed; a newer call cancels the one still waiting or running. */
    private fun load(debounced: Boolean, keepVisibleItems: Boolean = false) {
        loadJob?.cancel()
        val query = currentState.query.trim()
        loadJob = screenModelScope.launch {
            if (debounced) delay(SEARCH_DEBOUNCE_MS)
            pager.load(query, keepVisibleItems)
        }
    }

    private fun onPage(paged: Pager.State<String, GroupSummary>) {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        // With rows on screen a failed refresh is a message; with none it is the error view.
        val refreshFailed = !paged.isLoading && failure.isNotEmpty() && paged.items.isNotEmpty()
        updateState {
            it.copy(
                items = paged.items,
                page = paged.page,
                lastPage = paged.lastPage,
                total = paged.total,
                isLoading = paged.isLoading,
                isLoadingMore = paged.isLoadingMore,
                error = if (paged.items.isEmpty()) failure else "",
                loadMoreError = paged.loadMoreError.takeIf { e -> e.isNotEmpty() }?.screenErrorKey().orEmpty(),
                message = if (refreshFailed) failure else it.message,
                loaded = it.loaded || !paged.isLoading
            )
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
