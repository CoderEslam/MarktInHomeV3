package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CartUseCase
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import org.koin.compose.koinInject

/** Lets the cart badge reload after a successful cart change (add, quantity, remove, checkout). */
internal object CartBadgeUpdates {
    private val revision = MutableStateFlow(0)
    val changes = revision.asStateFlow()

    fun invalidate() {
        revision.update { it + 1 }
    }
}

/** The number of units in the cart, for the Cart tab's badge; reloads on every [CartBadgeUpdates.invalidate]. */
@Composable
internal fun rememberCartItemCount(): Int {
    val carts = koinInject<CartUseCase>()
    val count by produceState(initialValue = 0, carts) {
        CartBadgeUpdates.changes.collectLatest {
            val requestContext = currentCoroutineContext()
            carts.getCart { response ->
                requestContext.ensureActive()
                if (response is RequestState.Success) {
                    value = response.data.data?.count ?: 0
                }
            }
        }
    }
    return count
}
