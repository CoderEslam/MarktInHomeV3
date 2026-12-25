package com.doubleclick.marktinhome.ui.user

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import kotlinx.coroutines.launch

/** Feeds the shell: the parent categories listed in the drawer. */
class MainViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<MainState, MainEvent>(MainState()) {

    override val state = stateOnStart {
        categories()
    }

    override fun onEvent(event: MainEvent) {
        when (event) {
            is MainEvent.Reload -> categories()
        }
    }

    // A failure leaves the drawer empty: Home shows its own error and Retry.
    private fun categories() = screenModelScope.launch {
        catalogUseCase.getCategories { response ->
            response.handelState(
                onLoading = {},
                onSuccess = { body -> updateState { it.copy(categories = body.data.orEmpty()) } },
                onError = {}
            )
        }
    }
}
