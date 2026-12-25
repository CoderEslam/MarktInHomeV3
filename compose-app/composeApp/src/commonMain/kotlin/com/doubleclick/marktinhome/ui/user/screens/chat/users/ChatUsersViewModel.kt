package com.doubleclick.marktinhome.ui.user.screens.chat.users

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.ChatUsersPager
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * People to start a chat with, searched by name as the user types (after a [SEARCH_DEBOUNCE_MS]
 * pause, so each key press is not a request); an empty search lists everyone.
 */
class ChatUsersViewModel(
    chatUseCase: ChatUseCase
) : BaseViewModel<ChatUsersState, ChatUsersEvent>(ChatUsersState()) {

    private val pager = ChatUsersPager(chatUseCase)
    private var loadJob: Job? = null
    private var started = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load(debounced = false)
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> updateState { it.withPage(paged) } }
        }
    }

    override fun onEvent(event: ChatUsersEvent) {
        when (event) {
            is ChatUsersEvent.QueryChange -> search(event.query)
            ChatUsersEvent.Clear -> search("")
            ChatUsersEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            ChatUsersEvent.Retry -> load(debounced = false)
        }
    }

    private fun search(query: String) {
        if (query == currentState.query) return
        updateState { it.copy(query = query) }
        load(debounced = true)
    }

    private fun load(debounced: Boolean) {
        loadJob?.cancel()
        val query = currentState.query.trim()
        loadJob = screenModelScope.launch {
            if (debounced) delay(SEARCH_DEBOUNCE_MS)
            pager.load(query)
        }
    }

    private fun ChatUsersState.withPage(paged: Pager.State<String, ChatUser>): ChatUsersState = copy(
        items = paged.items,
        page = paged.page,
        lastPage = paged.lastPage,
        total = paged.total,
        isLoading = paged.isLoading,
        isLoadingMore = paged.isLoadingMore,
        error = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty(),
        loadMoreError = paged.loadMoreError.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
    )

    companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
