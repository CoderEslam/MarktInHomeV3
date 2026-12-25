package com.doubleclick.marktinhome.ui.user.screens.orders

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.usecase.MyOrdersPager
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The signed-in buyer's orders, newest first, one page at a time (see [MyOrdersPager]). */
class MyOrdersViewModel(
    orderUseCase: OrderUseCase
) : BaseViewModel<MyOrdersState, MyOrdersEvent>(MyOrdersState()) {

    private val pager = MyOrdersPager(orderUseCase)
    private var loadJob: Job? = null
    private var started = false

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
        // An order push in the foreground (accepted / cancelled): reload, keeping the rows on screen.
        screenModelScope.launch {
            OrderUpdates.changes.collect { change ->
                if (change == OrderUpdates.Change.Pushed) onEvent(MyOrdersEvent.Refresh)
            }
        }
    }

    override fun onEvent(event: MyOrdersEvent) {
        when (event) {
            MyOrdersEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            MyOrdersEvent.Retry -> load()
            MyOrdersEvent.Refresh -> {
                loadJob?.cancel()
                loadJob = screenModelScope.launch { pager.refresh() }
            }
            MyOrdersEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch { pager.load(Unit) }
    }

    private fun MyOrdersState.withPage(paged: Pager.State<Unit, Order>): MyOrdersState {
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
