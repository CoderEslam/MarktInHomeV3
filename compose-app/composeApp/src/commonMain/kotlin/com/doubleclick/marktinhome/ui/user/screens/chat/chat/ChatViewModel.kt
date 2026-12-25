package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessagePage
import com.doubleclick.domain.model.chat.MessageReply
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.chat.SendMessageRequest
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The chat with [userId]: the history (newest page first, older pages on demand), kept live by the
 * socket, and sending with a pending bubble that a failed send keeps for Retry.
 */
class ChatViewModel(
    private val chatUseCase: ChatUseCase,
    settingsManager: SettingsManager,
    private val userId: Long
) : BaseViewModel<ChatState, ChatEvent>(ChatState(myId = settingsManager.getUser().id)) {

    // Every send not confirmed yet, by its bubble's localKey (its clientId): Retry sends the same
    // request again, so the server keeps it as one message.
    private val pending = mutableMapOf<String, SendMessageRequest>()
    private val sending = mutableSetOf<String>()

    private var started = false
    private var historyLoaded = false
    private var isOpen = false
    private var lastMarkedId = 0L
    private var conversationId: Long? = null
    private var loadJob: Job? = null
    private var reconnectJob: Job? = null
    private var typingCooldown: Job? = null
    private var peerTypingJob: Job? = null

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        screenModelScope.launch {
            chatUseCase.socketEvents.collect { onSocketEvent(it) }
        }
    }

    override fun onEvent(event: ChatEvent) {
        when (event) {
            is ChatEvent.InputChanged -> onInput(event.text)
            ChatEvent.SendText -> sendText()
            is ChatEvent.Retry -> deliver(event.localKey)
            ChatEvent.LoadOlder -> loadOlder()
            is ChatEvent.ReplyTo -> updateState { it.copy(replyTo = event.message) }
            ChatEvent.CancelReply -> updateState { it.copy(replyTo = null) }
            is ChatEvent.Delete -> delete(event.messageId)
            ChatEvent.Opened -> open()
            ChatEvent.Closed -> close()
            ChatEvent.Reload -> load()
            ChatEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    override fun onDispose() {
        close()
        super.onDispose()
    }

    private fun open() {
        isOpen = true
        OpenChat.peerId.value = userId
        markReadIfNeeded()
    }

    /** Clears [OpenChat] only while it is still this chat (another chat may have been opened since). */
    private fun close() {
        isOpen = false
        OpenChat.peerId.compareAndSet(userId, null)
    }

    // History.

    private fun load() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            launch { loadPeer() }
            loadNewest(showLoading = true)
        }
    }

    private suspend fun loadPeer() {
        chatUseCase.getUser(userId) { response ->
            if (response is RequestState.Success) {
                response.data.data?.let { peer -> updateState { it.copy(peer = peer) } }
            }
        }
    }

    /** The newest page, merged into what is shown; [showLoading] for the first load (the loading or error view). */
    private suspend fun loadNewest(showLoading: Boolean) {
        chatUseCase.getMessages(userId, before = null, after = null) { response ->
            when (response) {
                is RequestState.Loading -> if (showLoading) updateState { it.copy(isLoading = true, error = "") }
                is RequestState.Success -> {
                    val page = response.data.data ?: MessagePage()
                    onPage(page)
                    // hasMore pages back from the oldest shown: only the first page sets it.
                    val firstPage = !historyLoaded
                    historyLoaded = true
                    updateState {
                        it.copy(isLoading = false, error = "", hasMore = if (firstPage) page.hasMore else it.hasMore)
                    }
                }
                is RequestState.Error -> if (showLoading) updateState {
                    val key = response.message.screenErrorKey()
                    if (it.items.isEmpty()) it.copy(isLoading = false, error = key)
                    else it.copy(isLoading = false, message = key)
                }
                RequestState.Idle -> Unit
            }
        }
    }

    private fun loadOlder() {
        if (currentState.isLoadingOlder || !currentState.hasMore) return
        val oldest = currentState.items.oldestId() ?: return
        updateState { it.copy(isLoadingOlder = true, loadOlderError = "") }
        screenModelScope.launch {
            chatUseCase.getMessages(userId, before = oldest, after = null) { response ->
                when (response) {
                    is RequestState.Success -> {
                        val page = response.data.data ?: MessagePage()
                        onPage(page)
                        updateState { it.copy(isLoadingOlder = false, hasMore = page.hasMore) }
                    }
                    is RequestState.Error -> updateState {
                        it.copy(isLoadingOlder = false, loadOlderError = response.message.screenErrorKey())
                    }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Back after a gap (Rulings 4 and 5): what came after the newest message shown, page after page
     * while there is more (at most [MAX_CATCH_UP_PAGES]), then the newest page again for deletes, and the
     * peer for presence.
     */
    private fun reconnect() {
        reconnectJob?.cancel()
        reconnectJob = screenModelScope.launch {
            launch { loadPeer() }
            catchUp()
            loadNewest(showLoading = false)
        }
    }

    private suspend fun catchUp() {
        var after = currentState.items.newestId() ?: return
        repeat(MAX_CATCH_UP_PAGES) {
            var more = false
            chatUseCase.getMessages(userId, before = null, after = after) { response ->
                if (response is RequestState.Success) {
                    val page = response.data.data ?: MessagePage()
                    onPage(page)
                    val newest = page.messages.maxOfOrNull { it.id }
                    more = page.hasMore && newest != null && newest > after
                    if (newest != null) after = maxOf(after, newest)
                }
            }
            if (!more) return
        }
    }

    private fun onPage(page: MessagePage) {
        merge(page.messages)
        seenUpTo(page.otherLastReadMessageId)
    }

    private fun merge(messages: List<Message>) {
        if (messages.isEmpty()) return
        if (conversationId == null) conversationId = messages.first().conversationId.takeIf { it > 0 }
        updateState { it.copy(items = it.items.mergeMessages(messages)) }
        // A send the socket confirmed first (or a failed one the server had kept after all) is done.
        val unsent = currentState.items.filter { it.sendState != SendState.SENT }.map { it.localKey }.toSet()
        pending.keys.retainAll(unsent)
        markReadIfNeeded()
    }

    /** The peer's read pointer only moves forward. */
    private fun seenUpTo(id: Long?) {
        if (id == null) return
        updateState { it.copy(peerLastReadId = maxOf(it.peerLastReadId ?: 0L, id)) }
    }

    /** Marks the peer's newest message read, once per new message, and only while the chat is on screen. */
    private fun markReadIfNeeded() {
        if (!isOpen) return
        val newest = currentState.items
            .filter { it.sendState == SendState.SENT && it.message.senderId == userId }
            .maxOfOrNull { it.message.id } ?: return
        if (newest <= lastMarkedId) return
        lastMarkedId = newest
        screenModelScope.launch { chatUseCase.markRead(userId, newest) {} }
    }

    // Sending.

    private fun sendText() {
        val body = currentState.input.trim()
        if (body.isEmpty()) return
        val replyTo = currentState.replyTo
        updateState { it.copy(input = "", replyTo = null) }
        send(SendMessageRequest(type = MessageType.TEXT, body = body, replyToId = replyTo?.id, clientId = newClientId()), replyTo)
    }

    /** Shows [request] at once as a pending bubble and sends it (every kind of message goes through here). */
    private fun send(request: SendMessageRequest, replyTo: Message?) {
        val localKey = request.clientId ?: return
        pending[localKey] = request
        val bubble = Message(
            senderId = currentState.myId,
            type = request.type,
            body = request.body,
            mediaUrl = request.mediaUrl,
            replyTo = replyTo?.toReply(),
            createdAt = Clock.System.now().toString(),
            clientId = localKey
        )
        updateState { it.copy(items = it.items + ChatMessageUi(bubble, SendState.SENDING, localKey)) }
        deliver(localKey)
    }

    /** Sends the pending request of [localKey]; a failure leaves the bubble FAILED, for Retry. */
    private fun deliver(localKey: String) {
        val request = pending[localKey] ?: return
        if (!sending.add(localKey)) return
        setSendState(localKey, SendState.SENDING)
        screenModelScope.launch {
            try {
                chatUseCase.send(userId, request) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val message = response.data.data
                            if (message == null) setSendState(localKey, SendState.FAILED)
                            else merge(listOf(if (message.clientId == null) message.copy(clientId = localKey) else message))
                        }
                        is RequestState.Error -> setSendState(localKey, SendState.FAILED)
                        else -> Unit
                    }
                }
            } finally {
                sending.remove(localKey)
            }
        }
    }

    /** Changes a bubble that is still pending (the server's copy may have replaced it already). */
    private fun setSendState(localKey: String, sendState: SendState) = updateState {
        it.copy(items = it.items.map { item ->
            if (item.localKey == localKey && item.sendState != SendState.SENT) item.copy(sendState = sendState) else item
        })
    }

    private fun delete(messageId: Long) {
        screenModelScope.launch {
            chatUseCase.deleteMessage(messageId) { response ->
                when (response) {
                    is RequestState.Success -> showDeleted(messageId)
                    is RequestState.Error -> updateState { it.copy(message = response.message.screenErrorKey()) }
                    else -> Unit
                }
            }
        }
    }

    private fun showDeleted(messageId: Long) = updateState {
        it.copy(
            items = it.items.markDeleted(messageId),
            replyTo = it.replyTo?.takeIf { reply -> reply.id != messageId }
        )
    }

    // Typing.

    /** Tells the peer I am typing, at most once per [TYPING_THROTTLE_MS]. */
    private fun onInput(text: String) {
        updateState { it.copy(input = text) }
        if (text.isBlank() || typingCooldown?.isActive == true) return
        chatUseCase.sendTyping(userId)
        typingCooldown = screenModelScope.launch { delay(TYPING_THROTTLE_MS) }
    }

    /** Shows "typing…" for [PEER_TYPING_MS] after the peer's latest typing frame. */
    private fun showPeerTyping() {
        peerTypingJob?.cancel()
        updateState { it.copy(peerTyping = true) }
        peerTypingJob = screenModelScope.launch {
            delay(PEER_TYPING_MS)
            updateState { it.copy(peerTyping = false) }
        }
    }

    private fun clearPeerTyping() {
        peerTypingJob?.cancel()
        peerTypingJob = null
        updateState { it.copy(peerTyping = false) }
    }

    // The live socket. A conversation has two people: a message is this chat's when the peer sent it,
    // or when I sent it here (a pending clientId) or in this conversation from another device.
    private fun onSocketEvent(event: ChatSocketEvent) {
        when (event) {
            is ChatSocketEvent.MessageReceived -> onMessage(event.message)
            is ChatSocketEvent.MessageDeleted -> showDeleted(event.messageId)
            // My own read (every send makes one) is my unread count, not the ticks.
            is ChatSocketEvent.Read -> if (event.userId == userId) seenUpTo(event.lastMessageId)
            is ChatSocketEvent.Typing -> if (event.fromUserId == userId) showPeerTyping()
            is ChatSocketEvent.Presence -> if (event.userId == userId) updateState {
                it.copy(peer = it.peer?.copy(online = event.online, lastSeenAt = event.lastSeenAt))
            }
            ChatSocketEvent.Connected -> reconnect()
            ChatSocketEvent.Disconnected -> Unit
        }
    }

    private fun onMessage(message: Message) {
        val fromPeer = message.senderId == userId
        val mine = message.senderId == currentState.myId &&
            (message.clientId?.let { it in pending } == true || (conversationId != null && message.conversationId == conversationId))
        if (!fromPeer && !mine) return
        if (fromPeer) clearPeerTyping()
        merge(listOf(message))
    }

    private fun Message.toReply() = MessageReply(
        id = id,
        senderId = senderId,
        type = type,
        preview = body.takeIf { type == MessageType.TEXT },
        deleted = deleted
    )

    @OptIn(ExperimentalUuidApi::class)
    private fun newClientId(): String = Uuid.random().toString()

    companion object {
        const val TYPING_THROTTLE_MS = 3_000L
        const val PEER_TYPING_MS = 5_000L
        const val MAX_CATCH_UP_PAGES = 5
    }
}
