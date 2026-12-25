package com.doubleclick.marktinhome.ui.user.screens.home

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.launch

class HomeViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<HomeState, HomeEvent>(HomeState()) {

    override val state = stateOnStart {
        home()
    }

    override fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.Retry -> home()
            is HomeEvent.Refresh -> home(refresh = true)
        }
    }

    /** Loads the home. With [refresh] and data already shown, the data stays under the spinner. */
    private fun home(refresh: Boolean = false) = screenModelScope.launch {
        catalogUseCase.getHome { response ->
            when (response) {
                is RequestState.Error -> updateState {
                    it.copy(isLoading = false, isRefreshing = false, error = response.message.screenErrorKey())
                }

                else -> response.handelState(
                    onLoading = {
                        updateState {
                            val showSkeleton = !(refresh && it.home != null)
                            it.copy(isLoading = showSkeleton, isRefreshing = !showSkeleton, error = "")
                        }
                    },
                    onSuccess = { body ->
                        updateState { it.copy(home = body.data, isLoading = false, isRefreshing = false, error = "") }
                    },
                    onError = {}
                )
            }
        }
    }
}
