package com.doubleclick.marktinhome.ui.user.screens.products

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.domain.usecase.ProductPager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * One paged product list for [query] (search, category or child category, brand, top deals).
 * A new sort cancels the request in flight; responses of superseded requests are dropped by the
 * [ProductPager].
 */
class ProductListViewModel(
    catalogUseCase: CatalogUseCase,
    private val query: ProductQuery
) : BaseViewModel<ProductListState, ProductListEvent>(ProductListState(sort = query.sort)) {

    private val pager = ProductPager(catalogUseCase)
    private var loadJob: Job? = null
    private var started = false
    private var sort = query.sort

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> updateState { it.withPage(paged) } }
        }
    }

    override fun onEvent(event: ProductListEvent) {
        when (event) {
            ProductListEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            ProductListEvent.Retry -> load()
            ProductListEvent.Refresh -> {
                loadJob?.cancel()
                loadJob = screenModelScope.launch { pager.refresh() }
            }
            is ProductListEvent.ChangeSort -> {
                if (event.sort == sort) return
                sort = event.sort
                updateState { it.copy(sort = event.sort) }
                load()
            }
            ProductListEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch { pager.load(query.copy(sort = sort)) }
    }

    private fun ProductListState.withPage(paged: Pager.State<ProductQuery, ProductSummary>): ProductListState {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        return copy(
            items = paged.items,
            page = paged.page,
            lastPage = paged.lastPage,
            total = paged.total,
            isLoading = paged.isLoading,
            isLoadingMore = paged.isLoadingMore,
            // With rows on screen a failed refresh is a message; with none it is the error view.
            error = if (paged.items.isEmpty()) failure else "",
            message = if (paged.items.isNotEmpty() && failure.isNotEmpty()) failure else message,
            loadMoreError = paged.loadMoreError.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        )
    }
}
