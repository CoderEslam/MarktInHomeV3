package com.doubleclick.marktinhome.ui.user.screens.product.comments

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.launch

/** The paged comments of one product (newest first) and the box to add one. */
class CommentsViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val productId: Long
) : BaseViewModel<CommentsState, CommentsEvent>(CommentsState()) {

    // Set before the first suspension so a second request right behind the first sends nothing.
    private var inFlight = false

    override val state = stateOnStart {
        if (currentState.page == 0 && currentState.error.isEmpty()) loadPage(1)
    }

    override fun onEvent(event: CommentsEvent) {
        when (event) {
            CommentsEvent.LoadMore -> {
                val now = currentState
                if (now.hasMore || (now.loadMoreError.isNotEmpty() && now.page >= 1)) loadPage(now.page + 1)
            }
            CommentsEvent.Retry -> loadPage(1)
            is CommentsEvent.BodyChanged -> updateState { it.copy(body = event.body.take(COMMENT_MAX_LENGTH)) }
            CommentsEvent.Send -> send()
            CommentsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun loadPage(page: Int) {
        if (inFlight) return
        inFlight = true
        screenModelScope.launch {
            try {
                    catalogUseCase.getComments(productId, page) { response ->
                        when (response) {
                            is RequestState.Loading -> updateState {
                                if (page == 1) it.copy(isLoading = true, error = "")
                                else it.copy(isLoadingMore = true, loadMoreError = "")
                            }
                            is RequestState.Success -> updateState {
                                val body = response.data
                                val rows = if (page == 1) body.data else it.items + body.data
                                it.copy(
                                    items = rows.distinctBy { c -> c.id },
                                    page = page,
                                    lastPage = body.meta.lastPage,
                                    total = body.meta.total,
                                    isLoading = false,
                                    isLoadingMore = false,
                                    error = "",
                                    loadMoreError = ""
                                )
                            }
                            is RequestState.Error -> updateState {
                                val key = response.message.screenErrorKey()
                                if (page == 1) it.copy(isLoading = false, error = key)
                                else it.copy(isLoadingMore = false, loadMoreError = key)
                            }
                            RequestState.Idle -> Unit
                        }
                    }
            } finally {
                inFlight = false
            }
        }
    }

    private var sending = false

    private fun send() {
        val text = currentState.body.trim()
        // isSending only turns true inside the coroutine, so two taps before it runs would both pass.
        if (text.isEmpty() || currentState.isSending || sending) return
        sending = true
        screenModelScope.launch {
            try {
            catalogUseCase.addComment(productId, text) { response ->
                when (response) {
                    is RequestState.Loading -> updateState { it.copy(isSending = true) }
                    is RequestState.Success -> updateState {
                        val created = response.data.data
                        it.copy(
                            isSending = false,
                            body = "",
                            items = if (created == null) it.items else (listOf(created) + it.items).distinctBy { c -> c.id },
                            total = it.total + 1
                        )
                    }
                    // The text stays so the user can send it again.
                    is RequestState.Error -> updateState {
                        it.copy(isSending = false, message = response.message.screenErrorKey())
                    }
                    RequestState.Idle -> Unit
                }
            }
            } finally {
                sending = false
            }
        }
    }
}
