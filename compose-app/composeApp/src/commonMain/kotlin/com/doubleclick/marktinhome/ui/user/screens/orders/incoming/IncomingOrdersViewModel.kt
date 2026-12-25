package com.doubleclick.marktinhome.ui.user.screens.orders.incoming

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.order.IncomingQuery
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.domain.usecase.IncomingOrdersPager
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
import com.doubleclick.marktinhome.ui.user.screens.orders.PendingDecision
import com.doubleclick.marktinhome.ui.user.screens.orders.decide
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The seller's orders for one status filter (Pending first), paged by [IncomingOrdersPager].
 * Accept / Cancel ask for confirmation, then replace the order in the list (under a status filter
 * it leaves the list); a 409 shows the server's text and reloads page 1.
 */
class IncomingOrdersViewModel(
    private val orderUseCase: OrderUseCase
) : BaseViewModel<IncomingOrdersState, IncomingOrdersEvent>(IncomingOrdersState()) {

    private val pager = IncomingOrdersPager(orderUseCase)
    private var loadJob: Job? = null
    private var started = false

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate).
    private var deciding = false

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
        screenModelScope.launch {
            OrderUpdates.changes.collect { change ->
                when (change) {
                    is OrderUpdates.Change.Decided -> applyDecided(change.order)
                    OrderUpdates.Change.AlreadyHandled, OrderUpdates.Change.Pushed -> load(keepVisibleItems = true)
                }
            }
        }
    }

    override fun onEvent(event: IncomingOrdersEvent) {
        when (event) {
            is IncomingOrdersEvent.SelectStatus -> {
                if (event.status == currentState.status) return
                updateState { it.copy(status = event.status) }
                load()
            }
            IncomingOrdersEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            IncomingOrdersEvent.Retry -> load()
            IncomingOrdersEvent.Refresh -> load(keepVisibleItems = true)
            is IncomingOrdersEvent.Decide -> {
                if (deciding) return
                updateState { it.copy(pendingDecision = PendingDecision(event.orderId, event.action)) }
            }
            IncomingOrdersEvent.DismissDecision ->
                if (!deciding) updateState { it.copy(pendingDecision = null) }
            IncomingOrdersEvent.ConfirmDecision -> confirm()
            IncomingOrdersEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load(keepVisibleItems: Boolean = false) {
        loadJob?.cancel()
        val query = IncomingQuery(currentState.status)
        loadJob = screenModelScope.launch { pager.load(query, keepVisibleItems) }
    }

    private fun confirm() {
        val decision = currentState.pendingDecision ?: return
        if (deciding) return
        deciding = true
        updateState { it.copy(isDeciding = true) }
        screenModelScope.launch {
            try {
                orderUseCase.decide(decision.orderId, decision.action) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            response.data.data?.let { applyDecided(it) }
                            updateState { it.copy(pendingDecision = null, isDeciding = false) }
                        }
                        is RequestState.Error -> {
                            updateState {
                                it.copy(
                                    pendingDecision = null,
                                    isDeciding = false,
                                    message = response.message.screenErrorKey()
                                )
                            }
                            // Someone else decided first: the list is out of date.
                            if (response.code == StatusCode.Conflict) load(keepVisibleItems = true)
                        }
                        RequestState.Loading, RequestState.Idle -> Unit
                    }
                }
            } finally {
                deciding = false
                updateState { it.copy(isDeciding = false) }
            }
        }
    }

    /** The decided order replaces its row; under a status filter it no longer matches and leaves. */
    private fun applyDecided(order: Order) {
        val filter = currentState.status
        val leaves = filter != null && order.orderStatus != filter
        val hadMore = currentState.hasMore
        pager.mutate { rows ->
            if (leaves) rows.filterNot { it.id == order.id }
            else rows.map { if (it.id == order.id) order else it }
        }
        // The server list shifted up by one: the next page would skip an order, so start again.
        if (leaves && hadMore) load(keepVisibleItems = true)
    }

    private fun IncomingOrdersState.withPage(paged: Pager.State<IncomingQuery, Order>): IncomingOrdersState {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        return copy(
            items = paged.items,
            page = paged.page,
            lastPage = paged.lastPage,
            total = paged.total,
            isLoading = paged.isLoading,
            isLoadingMore = paged.isLoadingMore,
            error = if (paged.items.isEmpty()) failure else "",
            message = if (paged.items.isNotEmpty() && failure.isNotEmpty()) failure else message,
            loadMoreError = paged.loadMoreError.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        )
    }
}
