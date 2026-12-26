package com.doubleclick.marktinhome.ui.user.screens.home

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import kotlinx.coroutines.launch

class HomeViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<HomeState, HomeEvent>(HomeState()) {

    // True from the start of a request until its answer: a Retry, a Refresh or the first load
    // never starts a second request while one is running.
    private var inFlight = false

    override val state = stateOnStart {
        home()
    }

    init {
        // An admin saved a category, trademark or ad: the home shows it, the data staying under the spinner.
        screenModelScope.launch {
            AdminCatalogUpdates.events.collect { home(refresh = true) }
        }
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.Retry -> home()
            is HomeEvent.Refresh -> home(refresh = true)
            is HomeEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    /** Loads the home. With [refresh] and data already shown, the data stays under the spinner. */
    private fun home(refresh: Boolean = false) {
        if (inFlight) return
        inFlight = true
        screenModelScope.launch {
            try {
                catalogUseCase.getHome { response ->
                    when (response) {
                        is RequestState.Error -> updateState {
                            val key = response.message.screenErrorKey()
                            // With content on screen it stays and the failure is a snackbar.
                            if (it.home != null) {
                                it.copy(isLoading = false, isRefreshing = false, message = key)
                            } else {
                                it.copy(isLoading = false, isRefreshing = false, error = key)
                            }
                        }

                        else -> response.handelState(
                            onLoading = {
                                updateState {
                                    val showSkeleton = !(refresh && it.home != null)
                                    it.copy(isLoading = showSkeleton, isRefreshing = !showSkeleton, error = "")
                                }
                            },
                            onSuccess = { body ->
                                updateState {
                                    it.copy(home = body.data, isLoading = false, isRefreshing = false, error = "")
                                }
                            },
                            onError = {}
                        )
                    }
                }
            } finally {
                inFlight = false
            }
        }
    }
}
