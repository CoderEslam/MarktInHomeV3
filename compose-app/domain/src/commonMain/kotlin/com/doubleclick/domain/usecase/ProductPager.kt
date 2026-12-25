package com.doubleclick.domain.usecase

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Pages through `GET products` for one query (same shape as ResturantKMP's OrderPager).
 *
 * - [load] starts a query on page 1 and replaces the list; [refresh] reloads the current query.
 * - [loadMore] appends the next page; rows already shown are not repeated.
 * - A response for a superseded query (or page) is dropped, so a slow old request can never
 *   overwrite newer results.
 * - A failed first page sets [State.error]; a failed next page keeps the rows already shown and
 *   sets [State.loadMoreError] ([loadMore] retries it).
 */
class ProductPager(private val catalogUseCase: CatalogUseCase) {

    data class State(
        val query: ProductQuery? = null,
        val items: List<ProductSummary> = emptyList(),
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

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var generation = 0

    /** Loads page 1 of [query]. With [keepVisibleItems] and the same query the rows stay under the spinner. */
    suspend fun load(query: ProductQuery, keepVisibleItems: Boolean = false) {
        val current = ++generation
        val previous = _state.value
        _state.value = if (keepVisibleItems && previous.query == query) {
            previous.copy(isLoading = true, isLoadingMore = false, error = "", loadMoreError = "")
        } else {
            State(query = query, isLoading = true)
        }
        fetch(query, page = 1, current)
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
        fetch(query, page = now.page + 1, generation)
    }

    private suspend fun fetch(query: ProductQuery, page: Int, requestGeneration: Int) {
        var result: RequestState<*> = RequestState.Error(GENERIC_ERROR)
        var data: com.doubleclick.domain.ApiPagedResponse<ProductSummary>? = null
        catalogUseCase.getProducts(query, page) {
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
                    items = rows.distinctBy { it.id },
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
