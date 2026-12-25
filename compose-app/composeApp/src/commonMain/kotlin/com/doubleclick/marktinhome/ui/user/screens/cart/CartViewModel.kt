package com.doubleclick.marktinhome.ui.user.screens.cart

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.usecase.CartUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.launch

private const val MIN_QUANTITY = 1
private const val MAX_QUANTITY = 99

/** The signed-in user's cart. Every answer of the backend is the whole cart, which replaces [CartState.cart]. */
class CartViewModel(
    private val cartUseCase: CartUseCase
) : BaseViewModel<CartState, CartEvent>(CartState()) {

    private var loading = false

    // False until the first load has answered: the first appearance is loaded by stateOnStart.
    private var loadedOnce = false

    // Rows whose change is running. Set before `launch`: a second tap right behind the first one
    // must see it (Voyager's screenModelScope is not immediate).
    private val inFlight = mutableSetOf<Long>()

    // Bumped by every answered change: a load that started before it carries an older cart.
    private var changes = 0

    override val state = stateOnStart {
        if (!loadedOnce && currentState.error.isEmpty()) load()
    }

    override fun onEvent(event: CartEvent) {
        when (event) {
            CartEvent.Retry -> load()
            CartEvent.Refresh -> load(refresh = true)
            CartEvent.Resume -> if (loadedOnce) load(refresh = true, quiet = true)
            is CartEvent.Increase -> quantityOf(event.itemId)?.let { if (it < MAX_QUANTITY) changeQuantity(event.itemId, it + 1) }
            is CartEvent.Decrease -> quantityOf(event.itemId)?.let { if (it > MIN_QUANTITY) changeQuantity(event.itemId, it - 1) }
            is CartEvent.Remove -> remove(event.itemId)
            CartEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun quantityOf(itemId: Long): Int? = currentState.cart.items.firstOrNull { it.id == itemId }?.quantity

    /** With [quiet] the rows stay as they are (no spinner) and a failure is not shown. */
    private fun load(refresh: Boolean = false, quiet: Boolean = false) {
        if (loading) return
        loading = true
        val changesAtStart = changes
        screenModelScope.launch {
            try {
                cartUseCase.getCart { response ->
                    when (response) {
                        is RequestState.Loading -> if (!quiet) updateState {
                            val keepRows = refresh && it.cart.items.isNotEmpty()
                            it.copy(isLoading = !keepRows, isRefreshing = keepRows, error = "")
                        }
                        is RequestState.Success -> {
                            loadedOnce = true
                            // The badge may have drifted (a change made elsewhere, another device): reload it.
                            CartBadgeUpdates.invalidate()
                            val answered = response.data.data ?: Cart()
                            updateState {
                                it.copy(
                                    // A change answered meanwhile is newer than this snapshot.
                                    cart = if (changes != changesAtStart) it.cart else answered,
                                    isLoading = false,
                                    isRefreshing = false
                                )
                            }
                        }
                        is RequestState.Error -> if (!quiet) updateState {
                            val key = response.message.screenErrorKey()
                            // Rows already shown stay; the failure is a snackbar.
                            if (it.cart.items.isNotEmpty()) it.copy(isLoading = false, isRefreshing = false, message = key)
                            else it.copy(isLoading = false, isRefreshing = false, error = key)
                        } else updateState { it.copy(isLoading = false, isRefreshing = false) }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    private fun changeQuantity(itemId: Long, quantity: Int) =
        mutate(itemId) { answer -> cartUseCase.update(itemId, quantity, answer) }

    private fun remove(itemId: Long) {
        if (quantityOf(itemId) == null) return
        mutate(itemId) { answer -> cartUseCase.remove(itemId, answer) }
    }

    private fun mutate(
        itemId: Long,
        call: suspend ((RequestState<ApiBaseResponse<Cart>>) -> Unit) -> Unit
    ) {
        if (!inFlight.add(itemId)) return
        updateState { it.copy(busyItemIds = it.busyItemIds + itemId) }
        screenModelScope.launch {
            try {
                call { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val answered = response.data.data
                            if (answered == null) {
                                updateState { it.copy(message = GENERIC_ERROR_KEY) }
                            } else {
                                changes++
                                CartBadgeUpdates.invalidate()
                                updateState { it.copy(cart = answered) }
                            }
                        }
                        // A 422 (quantity out of range) or a 404 (the item is gone) shows its text.
                        is RequestState.Error -> updateState {
                            val display = response.toErrorDisplay(displayedFields = emptySet())
                            it.copy(message = display.message.screenErrorKey())
                        }
                        else -> Unit
                    }
                }
            } finally {
                inFlight.remove(itemId)
                updateState { it.copy(busyItemIds = it.busyItemIds - itemId) }
            }
        }
    }
}
