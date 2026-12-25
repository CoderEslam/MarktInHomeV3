package com.doubleclick.marktinhome.ui.user

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.launch

/** Feeds the shell: the parent categories listed in the drawer. */
class MainViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<MainState, MainEvent>(MainState()) {

    private var inFlight = false

    override val state = stateOnStart {
        categories()
    }

    override fun onEvent(event: MainEvent) {
        when (event) {
            is MainEvent.Reload -> categories()
        }
    }

    private fun categories() {
        if (inFlight) return
        inFlight = true
        screenModelScope.launch {
            try {
                catalogUseCase.getCategories { response ->
                    when (response) {
                        is RequestState.Error -> updateState { it.copy(error = response.message.screenErrorKey()) }
                        else -> response.handelState(
                            onLoading = {},
                            onSuccess = { body -> updateState { it.copy(categories = body.data.orEmpty(), error = "") } },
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
