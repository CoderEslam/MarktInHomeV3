package com.doubleclick.marktinhome.ui.user.screens.products

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.launch

/** Finds the parent category (name and children) that [CategoryProductsScreen] shows as tabs. */
class CategoryProductsViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val parentCategoryId: Long
) : BaseViewModel<CategoryProductsState, CategoryProductsEvent>(CategoryProductsState()) {

    private var inFlight = false

    override val state = stateOnStart {
        categories()
    }

    override fun onEvent(event: CategoryProductsEvent) {
        when (event) {
            CategoryProductsEvent.Retry -> categories()
        }
    }

    private fun categories() {
        if (inFlight) return
        inFlight = true
        screenModelScope.launch {
            try {
                catalogUseCase.getCategories { response ->
                    when (response) {
                        RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                        is RequestState.Success -> {
                            val category = response.data.data.orEmpty().firstOrNull { it.id == parentCategoryId }
                            updateState {
                                if (category != null) it.copy(category = category, isLoading = false, error = "")
                                else it.copy(isLoading = false, error = GENERIC_KEY)
                            }
                        }
                        is RequestState.Error ->
                            updateState { it.copy(isLoading = false, error = response.message.screenErrorKey()) }
                        else -> Unit
                    }
                }
            } finally {
                inFlight = false
            }
        }
    }

    private companion object {
        const val GENERIC_KEY = "server_error_or_internet_connection_problem"
    }
}
