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

    // A reload the socket started (reconnect, a conversation not loaded yet) keeps the rows without
    // the pull-to-refresh spinner; only the user's own pull shows it.
    private var silentReload = false

    // A failed refresh over rows is reported once, by the request that failed: the pager keeps its
    // error while the socket changes rows, and those changes must not bring the snackbar back.
    private var reportFailure = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> onPage(paged) }
        }
        screenModelScope.launch {
            chatUseCase.socketEvents.collect { onSocketEvent(it) }
        }
    }

    override fun onEvent(event: ConversationsEvent) {
        when (event) {
            ConversationsEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            ConversationsEvent.Retry -> load()
            ConversationsEvent.Refresh -> refresh(silent = false)
            ConversationsEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load() = start(silent = false) { pager.load(Unit) }

    private fun refresh(silent: Boolean) = start(silent) { pager.refresh() }

    /** Page 1 again for the socket: quiet, unless the user's own pull is already showing its spinner. */
    private fun reloadQuietly() = refresh(silent = silentReload || !pager.state.value.isLoading)

    private fun start(silent: Boolean, request: suspend () -> Unit) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            // Set right before the pager marks itself loading (no suspension in between), so they
            // belong to this request.
            silentReload = silent
            reportFailure = !silent
            request()
        }
    }

    /** Changes loaded rows; while page 1 is loading, its answer would overwrite the change, so it loads again. */
    private fun changeRows(change: () -> Unit) {
        if (pager.state.value.isLoading) reloadQuietly() else change()
    }

    // The live socket keeps the rows current. A conversation has two people, so whoever is not
    // otherUser is me.
    private fun onSocketEvent(event: ChatSocketEvent) {
        when (event) {
            is ChatSocketEvent.MessageReceived -> changeRows { onMessage(event.message) }
            // My own read (from another device) clears the count; the peer's read is the chat's ticks.
            is ChatSocketEvent.Read -> changeRows {
                updateRows({ it.id == event.conversationId && it.otherUser.id != event.userId }) {
                    it.copy(unreadCount = 0)
                }
            }
            is ChatSocketEvent.Presence -> changeRows {
                updateRows({ it.otherUser.id == event.userId }) {
                    it.copy(otherUser = it.otherUser.copy(online = event.online, lastSeenAt = event.lastSeenAt))
                }
            }
            is ChatSocketEvent.MessageDeleted -> changeRows {
                updateRows({ it.id == event.conversationId && it.lastMessage?.id == event.messageId }) {
                    it.copy(lastMessage = it.lastMessage?.copy(deleted = true, body = null, mediaUrl = null))
                }
            }
            // Back after a gap: page 1 again, for what was missed.
            ChatSocketEvent.Connected -> reloadQuietly()
            ChatSocketEvent.Disconnected, is ChatSocketEvent.Typing -> Unit
        }
    }

    /** Moves the row to the top with [message] as its last one; a conversation not loaded yet reloads page 1. */
    private fun onMessage(message: Message) {
        if (pager.state.value.items.none { it.id == message.conversationId }) {
            reloadQuietly()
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

    private fun onPage(paged: Pager.State<Unit, Conversation>) {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        // With rows on screen a failed refresh is a message, once; with none it is the error view.
        val newMessage = failure.takeIf { reportFailure && !paged.isLoading && it.isNotEmpty() && paged.items.isNotEmpty() }
        if (!paged.isLoading) reportFailure = false
        val quiet = silentReload && paged.items.isNotEmpty()
        updateState {
            it.copy(
                items = paged.items,
                page = paged.page,
                lastPage = paged.lastPage,
                total = paged.total,
                isLoading = paged.isLoading && !quiet,
                isLoadingMore = paged.isLoadingMore,
                error = if (paged.items.isEmpty()) failure else "",
                message = newMessage ?: it.message,
                loadMoreError = paged.loadMoreError.takeIf { e -> e.isNotEmpty() }?.screenErrorKey().orEmpty()
            )
        }
    }
}
