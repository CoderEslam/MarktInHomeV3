package com.doubleclick.marktinhome.ui.user.screens.orders.details

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
import com.doubleclick.marktinhome.ui.user.screens.orders.decide
import kotlinx.coroutines.launch

/**
 * One order, read-only. For the seller ([asSeller]) a pending order can be accepted or cancelled
 * after a confirmation; the open seller list is told through [OrderUpdates].
 */
class OrderDetailsViewModel(
    private val orderUseCase: OrderUseCase,
    order: Order,
    asSeller: Boolean
) : BaseViewModel<OrderDetailsState, OrderDetailsEvent>(OrderDetailsState(order = order, asSeller = asSeller)) {

    // Set before `launch`, see IncomingOrdersViewModel.
    private var deciding = false

    override fun onEvent(event: OrderDetailsEvent) {
        when (event) {
            is OrderDetailsEvent.Decide ->
                if (currentState.canDecide && !deciding) updateState { it.copy(pendingAction = event.action) }
            OrderDetailsEvent.DismissDecision -> if (!deciding) updateState { it.copy(pendingAction = null) }
            OrderDetailsEvent.ConfirmDecision -> confirm()
            OrderDetailsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun confirm() {
        val action = currentState.pendingAction ?: return
        if (!currentState.canDecide || deciding) return
        deciding = true
        updateState { it.copy(isDeciding = true) }
        screenModelScope.launch {
            try {
                orderUseCase.decide(currentState.order.id, action) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val decided = response.data.data
                            if (decided != null) OrderUpdates.decided(decided)
                            updateState { it.copy(order = decided ?: it.order, pendingAction = null, isDeciding = false) }
                        }
                        is RequestState.Error -> {
                            val conflict = response.code == StatusCode.Conflict
                            if (conflict) OrderUpdates.alreadyHandled()
                            updateState {
                                it.copy(
                                    pendingAction = null,
                                    isDeciding = false,
                                    alreadyHandled = conflict || it.alreadyHandled,
                                    message = response.message.screenErrorKey()
                                )
                            }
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
}
