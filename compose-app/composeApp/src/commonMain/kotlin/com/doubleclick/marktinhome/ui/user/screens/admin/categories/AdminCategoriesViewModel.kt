package com.doubleclick.marktinhome.ui.user.screens.admin.categories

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

/**
 * The categories with their sub-categories, for an admin. A delete the server refuses (403, or 409
 * for a category still in use) keeps its row and shows the server's message.
 */
class AdminCategoriesViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val adminUseCase: AdminCatalogUseCase
) : BaseViewModel<AdminCategoriesState, AdminCategoriesEvent>(AdminCategoriesState()) {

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

    override fun onEvent(event: AdminCategoriesEvent) {
        when (event) {
            AdminCategoriesEvent.Retry -> load()
            AdminCategoriesEvent.Refresh -> load(refresh = true)
            is AdminCategoriesEvent.ToggleExpanded -> updateState {
                it.copy(expanded = if (event.id in it.expanded) it.expanded - event.id else it.expanded + event.id)
            }
            is AdminCategoriesEvent.AskDelete -> if (!deleting) updateState { it.copy(pendingDelete = AdminCategoryDelete(event.id, event.isChild)) }
            AdminCategoriesEvent.DismissDelete -> if (!deleting) updateState { it.copy(pendingDelete = null) }
            AdminCategoriesEvent.ConfirmDelete -> delete()
            AdminCategoriesEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load(refresh: Boolean = false) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            catalogUseCase.getCategories { response ->
                when (response) {
                    RequestState.Loading -> updateState {
                        if (refresh || it.categories.isNotEmpty()) it.copy(isRefreshing = true) else it.copy(isLoading = true, error = "")
                    }
                    is RequestState.Success -> updateState {
                        it.copy(
                            categories = response.data.data.orEmpty().sortedBy { parent -> parent.sortOrder },
                            isLoading = false, isRefreshing = false, error = ""
                        )
                    }
                    is RequestState.Error -> updateState {
                        val failure = response.message.screenErrorKey()
                        // Rows already on screen stay; the failure is a message over them.
                        if (it.categories.isEmpty()) it.copy(isLoading = false, isRefreshing = false, error = failure)
                        else it.copy(isLoading = false, isRefreshing = false, message = failure)
                    }
                    RequestState.Idle -> Unit
                }
            }
        }
    }

    private fun delete() {
        val target = currentState.pendingDelete ?: return
        if (deleting) return
        deleting = true
        updateState { it.copy(isDeleting = true) }
        screenModelScope.launch {
            try {
                // Leaving the screen does not cancel a delete the admin confirmed.
                withContext(NonCancellable) {
                    val answer: (RequestState<*>) -> Unit = { response ->
                        when (response) {
                            is RequestState.Success<*> -> updateState { it.without(target) }
                            is RequestState.Error -> updateState { it.copy(message = response.message.screenErrorKey()) }
                            else -> Unit
                        }
                    }
                    if (target.isChild) adminUseCase.deleteChildCategory(target.id, answer)
                    else adminUseCase.deleteCategory(target.id, answer)
                }
            } finally {
                deleting = false
                updateState { it.copy(pendingDelete = null, isDeleting = false) }
            }
        }
    }

    private fun AdminCategoriesState.without(target: AdminCategoryDelete) = copy(
        categories = if (target.isChild) {
            categories.map { parent -> parent.copy(children = parent.children.filterNot { it.id == target.id }) }
        } else {
            categories.filterNot { it.id == target.id }
        }
    )
}
