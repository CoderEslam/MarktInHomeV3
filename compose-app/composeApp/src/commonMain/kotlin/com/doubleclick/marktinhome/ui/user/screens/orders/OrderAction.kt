package com.doubleclick.marktinhome.ui.user.screens.orders

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.usecase.OrderUseCase
import kotlinx.coroutines.channels.BufferOverflow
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
 * Tells the open order lists what changed: an order was decided on the details screen (replace
 * it), turned out to be already handled (reload page 1), or an order push arrived while the app is
 * in the foreground (the push is only a hint: the lists reload page 1 from the API).
 */
object OrderUpdates {
    sealed interface Change {
        data class Decided(val order: Order) : Change
        data object AlreadyHandled : Change
        data object Pushed : Change
    }

    // A listener that falls behind loses the oldest change, never the newest: tryEmit always succeeds.
    private val _changes = MutableSharedFlow<Change>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val changes: SharedFlow<Change> = _changes.asSharedFlow()

    fun decided(order: Order) {
        _changes.tryEmit(Change.Decided(order))
    }

    fun alreadyHandled() {
        _changes.tryEmit(Change.AlreadyHandled)
    }

    /** An ORDER push arrived in the foreground (Android: MarktMessagingService). */
    fun pushed() {
        _changes.tryEmit(Change.Pushed)
    }
}
