package com.doubleclick.marktinhome.ui.user.screens.favorites

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.launch

/** The signed-in user's favorite products (not paged by the backend). */
class FavoritesViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<FavoritesState, FavoritesEvent>(FavoritesState()) {

    private var inFlight = false

    // False until the first load has answered: the first appearance is loaded by stateOnStart.
    private var loadedOnce = false

    // Ids removed since the running load started. A load answers with a snapshot that may predate
    // the removal, so these are dropped from it instead of coming back.
    private val removedSinceLoadStarted = mutableSetOf<Long>()

    override val state = stateOnStart {
        if (currentState.items.isEmpty() && currentState.error.isEmpty()) load()
    }

    override fun onEvent(event: FavoritesEvent) {
        when (event) {
            FavoritesEvent.Retry -> load()
            FavoritesEvent.Refresh -> load(refresh = true)
            FavoritesEvent.Resume -> if (loadedOnce) load(refresh = true, quiet = true)
            is FavoritesEvent.Remove -> remove(event.productId)
            FavoritesEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    /** With [quiet] the rows stay as they are (no spinner) and a failure is not shown. */
    private fun load(refresh: Boolean = false, quiet: Boolean = false) {
        if (inFlight) return
        inFlight = true
        removedSinceLoadStarted.clear()
        screenModelScope.launch {
            try {
                catalogUseCase.getFavorites { response ->
                    when (response) {
                        is RequestState.Loading -> if (!quiet) updateState {
                            val keepRows = refresh && it.items.isNotEmpty()
                            it.copy(isLoading = !keepRows, isRefreshing = keepRows, error = "")
                        }
                        is RequestState.Success -> {
                            loadedOnce = true
                            updateState {
                                val rows = response.data.data.orEmpty().filterNot { p -> p.id in removedSinceLoadStarted }
                                it.copy(items = rows, isLoading = false, isRefreshing = false)
                            }
                        }
                        is RequestState.Error -> if (!quiet) updateState {
                            val key = response.message.screenErrorKey()
                            // Rows already shown stay; the failure is a snackbar.
                            if (it.items.isNotEmpty()) it.copy(isLoading = false, isRefreshing = false, message = key)
                            else it.copy(isLoading = false, isRefreshing = false, error = key)
                        }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                inFlight = false
            }
        }
    }

    /** Drops the row at once; a failure puts it back (same place) and shows the message. */
    private fun remove(productId: Long) {
        val before = currentState.items
        val index = before.indexOfFirst { it.id == productId }
        if (index < 0) return
        val removed = before[index]
        removedSinceLoadStarted += productId
        updateState { it.copy(items = it.items.filterNot { p -> p.id == productId }) }
        screenModelScope.launch {
            catalogUseCase.removeFavorite(productId) { response ->
                if (response is RequestState.Error) {
                    removedSinceLoadStarted -= productId
                    updateState {
                        val restored = it.items.toMutableList().apply { add(index.coerceAtMost(size), removed) }
                        it.copy(items = restored, message = response.message.screenErrorKey())
                    }
                }
            }
        }
    }
}
