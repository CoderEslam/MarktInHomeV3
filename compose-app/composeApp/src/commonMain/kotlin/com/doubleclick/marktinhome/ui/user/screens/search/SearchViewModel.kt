package com.doubleclick.marktinhome.ui.user.screens.search

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import kotlinx.coroutines.launch

/** The query being typed, and the signed-in user's recent searches (from `GET home`) as chips. */
class SearchViewModel(
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<SearchState, SearchEvent>(SearchState()) {

    override val state = stateOnStart {
        recentSearches()
    }

    override fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.QueryChange -> updateState { it.copy(query = event.query) }
            SearchEvent.Clear -> updateState { it.copy(query = "") }
        }
    }

    private fun recentSearches() = screenModelScope.launch {
        catalogUseCase.getHome { response ->
            // The chips are optional; a failure leaves the search itself usable.
            response.getSuccessDataOrNull()?.data?.let { home ->
                updateState { it.copy(recentSearches = home.recentSearches) }
            }
        }
    }
}
