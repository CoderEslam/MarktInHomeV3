package com.doubleclick.marktinhome.ui.user.screens.orders

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.usecase.OrderUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** What the seller can do with a pending order. */
enum class OrderAction { ACCEPT, CANCEL }

/** Runs [action] on the order through the matching endpoint. */
suspend fun OrderUseCase.decide(
    orderId: Long,
    action: OrderAction,
    response: (RequestState<ApiBaseResponse<Order>>) -> Unit
) = when (action) {
    OrderAction.ACCEPT -> accept(orderId, response)
    OrderAction.CANCEL -> cancel(orderId, response)
}

/** The seller's decision on [orderId] waits for a yes in a dialog. */
data class PendingDecision(val orderId: Long, val action: OrderAction)

/**
 * Tells the open seller list what happened on the details screen: an order was decided (replace
 * it) or turned out to be already handled (reload page 1).
 */
object OrderUpdates {
    sealed interface Change {
        data class Decided(val order: Order) : Change
        data object AlreadyHandled : Change
    }

    private val _changes = MutableSharedFlow<Change>(extraBufferCapacity = 8)
    val changes: SharedFlow<Change> = _changes.asSharedFlow()

    fun decided(order: Order) {
        _changes.tryEmit(Change.Decided(order))
    }

    fun alreadyHandled() {
        _changes.tryEmit(Change.AlreadyHandled)
    }
}
