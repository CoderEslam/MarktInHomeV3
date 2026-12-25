package com.doubleclick.marktinhome.ui.user.screens.chat.conversations

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.ConversationsPager
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * My conversations, the newest message first, one page at a time (see [ConversationsPager]), kept
 * current by the live socket ([ChatUseCase.socketEvents]).
 */
class ConversationsViewModel(
    chatUseCase: ChatUseCase
) : BaseViewModel<ConversationsState, ConversationsEvent>(ConversationsState()) {

    private val pager = ConversationsPager(chatUseCase)
    private var loadJob: Job? = null
    private var started = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> updateState { it.withPage(paged) } }
        }
        screenModelScope.launch {
            chatUseCase.socketEvents.collect { onSocketEvent(it) }
        }
    }

    override fun onEvent(event: ConversationsEvent) {
        when (event) {
            ConversationsEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            ConversationsEvent.Retry -> load()
            ConversationsEvent.Refresh -> refresh()
            ConversationsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch { pager.load(Unit) }
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch { pager.refresh() }
    }

    // The live socket keeps the rows current. A conversation has two people, so whoever is not
    // otherUser is me.
    private fun onSocketEvent(event: ChatSocketEvent) {
        when (event) {
            is ChatSocketEvent.MessageReceived -> onMessage(event.message)
            // My own read (from another device) clears the count; the peer's read is the chat's ticks.
            is ChatSocketEvent.Read -> updateRows({ it.id == event.conversationId && it.otherUser.id != event.userId }) {
                it.copy(unreadCount = 0)
            }
            is ChatSocketEvent.Presence -> updateRows({ it.otherUser.id == event.userId }) {
                it.copy(otherUser = it.otherUser.copy(online = event.online, lastSeenAt = event.lastSeenAt))
            }
            is ChatSocketEvent.MessageDeleted -> updateRows({ it.id == event.conversationId && it.lastMessage?.id == event.messageId }) {
                it.copy(lastMessage = it.lastMessage?.copy(deleted = true, body = null, mediaUrl = null))
            }
            // Back after a gap: page 1 again, for what was missed.
            ChatSocketEvent.Connected -> refresh()
            ChatSocketEvent.Disconnected, is ChatSocketEvent.Typing -> Unit
        }
    }

    /** Moves the row to the top with [message] as its last one; a conversation not loaded yet reloads page 1. */
    private fun onMessage(message: Message) {
        if (pager.state.value.items.none { it.id == message.conversationId }) {
            refresh()
            return
        }
        pager.mutate { rows ->
            val row = rows.firstOrNull { it.id == message.conversationId } ?: return@mutate rows
            // Already shown (a frame sent twice, or one older than the row): nothing changes.
            val shownId = row.lastMessage?.id
            if (shownId != null && shownId >= message.id) return@mutate rows
            val peer = row.otherUser.id
            val unread = message.senderId == peer && OpenChat.peerId.value != peer
            val updated = row.copy(
                lastMessage = message,
                lastMessageAt = message.createdAt,
                unreadCount = if (unread) row.unreadCount + 1 else row.unreadCount
            )
            listOf(updated) + rows.filterNot { it.id == row.id }
        }
    }

    private fun updateRows(match: (Conversation) -> Boolean, change: (Conversation) -> Conversation) {
        pager.mutate { rows -> rows.map { if (match(it)) change(it) else it } }
    }

    private fun ConversationsState.withPage(paged: Pager.State<Unit, Conversation>): ConversationsState {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        return copy(
            items = paged.items,
            page = paged.page,
            lastPage = paged.lastPage,
            total = paged.total,
            isLoading = paged.isLoading,
            isLoadingMore = paged.isLoadingMore,
            // With rows on screen a failed refresh is a message; with none it is the error view.
            error = if (paged.items.isEmpty()) failure else "",
            message = if (paged.items.isNotEmpty() && failure.isNotEmpty()) failure else message,
            loadMoreError = paged.loadMoreError.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        )
    }
}
