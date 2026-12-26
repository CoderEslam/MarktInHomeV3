package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pages through one of the backend's paged lists for a query [Q] (same shape as ResturantKMP's
 * OrderPager); [ProductPager] and the order lists are built on it.
 *
 * - [load] starts a query on page 1 and replaces the list; [refresh] reloads the current query.
 * - [loadMore] appends the next page; rows already shown are not repeated ([idOf] says which).
 * - A response for a superseded query (or page) is dropped, so a slow old request can never
 *   overwrite newer results.
 * - A failed first page sets [State.error]; a failed next page keeps the rows already shown and
 *   sets [State.loadMoreError] ([loadMore] retries it).
 * - [mutate] changes the rows already loaded (an order was accepted and must change or leave);
 *   [addToTotal] counts a row that will come with a later page.
 */
open class Pager<Q : Any, T>(
    private val idOf: (T) -> Any,
    private val fetch: suspend (query: Q, page: Int, response: (RequestState<ApiPagedResponse<T>>) -> Unit) -> Unit
) {

    data class State<Q, T>(
        val query: Q? = null,
        val items: List<T> = emptyList(),
        /** Last page loaded (0 before the first one arrives). */
        val page: Int = 0,
        val lastPage: Int = 1,
        val total: Int = 0,
        // True from the start: the first page is always loading on entry.
        val isLoading: Boolean = true,
        val isLoadingMore: Boolean = false,
        val error: String = "",
        val loadMoreError: String = ""
    ) {
        val hasMore: Boolean get() = page in 1 until lastPage
    }

    private val _state = MutableStateFlow(State<Q, T>())
    val state: StateFlow<State<Q, T>> = _state.asStateFlow()

    private var generation = 0

    /** Loads page 1 of [query]. With [keepVisibleItems] and the same query the rows stay under the spinner. */
    suspend fun load(query: Q, keepVisibleItems: Boolean = false) {
        val current = ++generation
        val previous = _state.value
        _state.value = if (keepVisibleItems && previous.query == query) {
            previous.copy(isLoading = true, isLoadingMore = false, error = "", loadMoreError = "")
        } else {
            State(query = query, isLoading = true)
        }
        fetchPage(query, page = 1, current)
    }

    suspend fun refresh() {
        _state.value.query?.let { load(it, keepVisibleItems = true) }
    }

    /** Appends the next page; does nothing while a request is running or at the end of the list. */
    suspend fun loadMore() {
        val now = _state.value
        val query = now.query ?: return
        if (!now.hasMore && now.loadMoreError.isEmpty()) return
        if (now.isLoading || now.isLoadingMore) return
        // Set before the first suspension: a second call right behind this one sees it and returns.
        _state.update { it.copy(isLoadingMore = true, loadMoreError = "", error = "") }
        fetchPage(query, page = now.page + 1, generation)
    }

    /** Changes the rows loaded so far; the total follows when rows are added or removed. */
    fun mutate(transform: (List<T>) -> List<T>) {
        _state.update { s ->
            val rows = transform(s.items)
            s.copy(items = rows, total = (s.total + rows.size - s.items.size).coerceAtLeast(0))
        }
    }

    /** Changes only the total: a row added on the server that comes with a page not loaded yet. */
    fun addToTotal(delta: Int) {
        _state.update { it.copy(total = (it.total + delta).coerceAtLeast(0)) }
    }

    private suspend fun fetchPage(query: Q, page: Int, requestGeneration: Int) {
        var result: RequestState<*> = RequestState.Error(GENERIC_ERROR)
        var data: ApiPagedResponse<T>? = null
        fetch(query, page) {
            if (it is RequestState.Success) {
                result = it
                data = it.data
            } else if (it is RequestState.Error) result = it
        }
        if (requestGeneration != generation) return

        val body = data
        val failure = result as? RequestState.Error
        when {
            body != null -> _state.update { s ->
                val rows = if (page == 1) body.data else s.items + body.data
                s.copy(
                    items = rows.distinctBy(idOf),
                    page = page,
                    lastPage = body.meta.lastPage,
                    total = body.meta.total,
                    isLoading = false,
                    isLoadingMore = false,
                    error = "",
                    loadMoreError = ""
                )
            }

            page == 1 -> _state.update { it.copy(isLoading = false, error = failure?.message ?: GENERIC_ERROR) }
            else -> _state.update { it.copy(isLoadingMore = false, loadMoreError = failure?.message ?: GENERIC_ERROR) }
        }
    }

    companion object {
        private const val GENERIC_ERROR = "server_error_or_internet_connection_problem"
    }
}
