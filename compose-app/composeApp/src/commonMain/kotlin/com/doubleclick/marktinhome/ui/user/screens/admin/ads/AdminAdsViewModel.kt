package com.doubleclick.marktinhome.ui.user.screens.admin.ads

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.AdminCatalogUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The ads for an admin. A delete the server refuses keeps its row and shows the server's message. */
class AdminAdsViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val adminUseCase: AdminCatalogUseCase
) : BaseViewModel<AdminAdsState, AdminAdsEvent>(AdminAdsState()) {

    private var loadJob: Job? = null
    private var started = false

    // Set before `launch`: a second tap right behind the first one must see it.
    private var deleting = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        // A form saved something: show it.
        screenModelScope.launch {
            AdminCatalogUpdates.events.collect { load(refresh = true) }
        }
    }

    override fun onEvent(event: AdminAdsEvent) {
        when (event) {
            AdminAdsEvent.Retry -> load()
            AdminAdsEvent.Refresh -> load(refresh = true)
            is AdminAdsEvent.AskDelete -> if (!deleting) updateState { it.copy(pendingDelete = event.id) }
            AdminAdsEvent.DismissDelete -> if (!deleting) updateState { it.copy(pendingDelete = null) }
            AdminAdsEvent.ConfirmDelete -> delete()
            AdminAdsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load(refresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            catalogUseCase.getAds { response ->
                when (response) {
                    RequestState.Loading -> updateState {
                        if (refresh || it.ads.isNotEmpty()) it.copy(isRefreshing = true) else it.copy(isLoading = true, error = "")
                    }
                    is RequestState.Success -> updateState {
                        it.copy(ads = response.data.data.orEmpty(), isLoading = false, isRefreshing = false, error = "")
                    }
                    is RequestState.Error -> updateState {
                        val failure = response.message.screenErrorKey()
                        // Rows already on screen stay; the failure is a message over them.
                        if (it.ads.isEmpty()) it.copy(isLoading = false, isRefreshing = false, error = failure)
                        else it.copy(isLoading = false, isRefreshing = false, message = failure)
                    }
                    RequestState.Idle -> Unit
                }
            }
        }
    }

    private fun delete() {
        val id = currentState.pendingDelete ?: return
        if (deleting) return
        deleting = true
        updateState { it.copy(isDeleting = true) }
        screenModelScope.launch {
            try {
                // Leaving the screen does not cancel a delete the admin confirmed.
                withContext(NonCancellable) {
                    adminUseCase.deleteAd(id) { response ->
                        when (response) {
                            is RequestState.Success -> updateState { it.copy(ads = it.ads.filterNot { row -> row.id == id }) }
                            is RequestState.Error -> updateState { it.copy(message = response.message.screenErrorKey()) }
                            else -> Unit
                        }
                    }
                }
            } finally {
                deleting = false
                updateState { it.copy(pendingDelete = null, isDeleting = false) }
            }
        }
    }
}
