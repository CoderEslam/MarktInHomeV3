package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessagePage
import com.doubleclick.domain.model.chat.MessageReply
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.chat.SendMessageRequest
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The chat with [userId]: the history (newest page first, older pages on demand), kept live by the
 * socket, and sending with a pending bubble that a failed send keeps for Retry (a photo, video, voice
 * message or PDF is uploaded first).
 */
class ChatViewModel(
    private val chatUseCase: ChatUseCase,
    private val uploadUseCase: UploadUseCase,
    settingsManager: SettingsManager,
    private val userId: Long
) : BaseViewModel<ChatState, ChatEvent>(ChatState(myId = settingsManager.getUser().id)) {

    // Every send not confirmed yet, by its bubble's localKey (its clientId): Retry sends the same
    // request again, so the server keeps it as one message.
    private val pending = mutableMapOf<String, SendMessageRequest>()
    private val sending = mutableSetOf<String>()

    // Every file not uploaded yet (or whose upload failed, for Retry), by localKey. Once uploaded it
    // moves to [pending] with its URL, so Retry after a failed send does not upload it again.
    private val uploads = mutableMapOf<String, PendingUpload>()

    private var started = false
    private var historyLoaded = false
    private var isOpen = false
    // The peer's newest message the server confirmed read, and the one being marked now.
    private var lastMarkedId = 0L
    private var markingId = 0L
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
            is ChatEvent.SendImage -> sendMedia(event.image.bytes, event.image.fileName, event.image.mimeType, MessageType.IMAGE)
            is ChatEvent.SendFile -> sendMedia(event.file.bytes, event.file.fileName, event.file.mimeType, event.type)
            is ChatEvent.SendContact -> sendContact(event.card)
            is ChatEvent.SendLocation -> sendNow(MessageType.LOCATION, locationBody(event.lat, event.lng))
            is ChatEvent.Retry -> if (event.localKey in uploads) upload(event.localKey) else deliver(event.localKey)
            ChatEvent.LoadOlder -> loadOlder()
            is ChatEvent.ReplyTo -> updateState { it.copy(replyTo = event.message) }
            ChatEvent.CancelReply -> updateState { it.copy(replyTo = null) }
            is ChatEvent.Delete -> delete(event.messageId)
            ChatEvent.Opened -> open()
            ChatEvent.Closed -> close()
            ChatEvent.Reload -> load()
            ChatEvent.ClearMessage -> updateState { it.copy(message = "") }
            is ChatEvent.ShowMessage -> updateState { it.copy(message = event.key) }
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

    /**
     * The newest page, merged into what is shown; [showLoading] for the first load (the loading or error
     * view). With [replace] it takes the place of every message shown (the unsent bubbles stay), and
     * older ones load again when scrolled to.
     */
    private suspend fun loadNewest(showLoading: Boolean, replace: Boolean = false) {
        chatUseCase.getMessages(userId, before = null, after = null) { response ->
            when (response) {
                is RequestState.Loading -> if (showLoading) updateState { it.copy(isLoading = true, error = "") }
                is RequestState.Success -> {
                    val page = response.data.data ?: MessagePage()
                    if (replace) updateState { it.copy(items = it.items.filter { item -> item.sendState != SendState.SENT }) }
                    onPage(page)
                    // hasMore pages back from the oldest shown: only the first page sets it.
                    val firstPage = !historyLoaded
                    historyLoaded = true
                    updateState {
                        it.copy(
                            isLoading = false,
                            error = "",
                            hasMore = when {
                                replace -> true
                                firstPage -> page.hasMore
                                else -> it.hasMore
                            }
                        )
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
     * peer for presence. When even that was not all of it, the newest page replaces the list, so no
     * hidden gap stays between what was caught up and the newest messages.
     */
    private fun reconnect() {
        // A read that failed while away is sent again.
        lastMarkedId = 0L
        markingId = 0L
        reconnectJob?.cancel()
        reconnectJob = screenModelScope.launch {
            launch { loadPeer() }
            val complete = catchUp()
            loadNewest(showLoading = false, replace = !complete)
        }
    }

    /** False when [MAX_CATCH_UP_PAGES] were not enough to reach the newest message. */
    private suspend fun catchUp(): Boolean {
        var after = currentState.items.newestId() ?: return true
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
            if (!more) return true
        }
        return false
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
        if (newest <= maxOf(lastMarkedId, markingId)) return
        markingId = newest
        screenModelScope.launch {
            chatUseCase.markRead(userId, newest) { response ->
                when (response) {
                    is RequestState.Success -> lastMarkedId = maxOf(lastMarkedId, newest)
                    // Not read on the server: the next trigger (a message, coming back) tries again.
                    is RequestState.Error -> if (markingId == newest) markingId = lastMarkedId
                    else -> Unit
                }
            }
        }
    }

    // Sending.

    private fun sendText() {
        val body = currentState.input.trim()
        if (body.isEmpty()) return
        val replyTo = currentState.replyTo
        updateState { it.copy(input = "", replyTo = null) }
        send(SendMessageRequest(type = MessageType.TEXT, body = body, replyToId = replyTo?.id, clientId = newClientId()), replyTo)
    }

    /** A CONTACT or LOCATION message: nothing to upload, so it is sent at once. */
    private fun sendNow(type: MessageType, body: String) {
        val replyTo = currentState.replyTo
        updateState { it.copy(replyTo = null) }
        send(SendMessageRequest(type = type, body = body, replyToId = replyTo?.id, clientId = newClientId()), replyTo)
    }

    private fun sendContact(card: ContactCard) {
        val body = contactBody(card)
        if (body == null) updateState { it.copy(message = "chat_contact_no_phone") }
        else sendNow(MessageType.CONTACT, body)
    }

    /** Shows [request] at once as a pending bubble and sends it (every kind of message goes through here). */
    private fun send(request: SendMessageRequest, replyTo: Message?) {
        val localKey = request.clientId ?: return
        pending[localKey] = request
        showPending(request, replyTo)
        deliver(localKey)
    }

    /** Adds the pending bubble of [request] (its localKey is the clientId) under the others. */
    private fun showPending(request: SendMessageRequest, replyTo: Message?) {
        val localKey = request.clientId ?: return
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
    }

    /**
     * An IMAGE, VIDEO, VOICE or FILE message: checked against the backend's limits first, shown as
     * "Uploading…", uploaded, then sent with the uploaded URL (a FILE with its name as the body).
     */
    private fun sendMedia(bytes: ByteArray, fileName: String, mimeType: String, type: MessageType) {
        mediaProblem(type, mimeType, bytes.size)?.let { key ->
            updateState { it.copy(message = key) }
            return
        }
        val replyTo = currentState.replyTo
        updateState { it.copy(replyTo = null) }
        val request = SendMessageRequest(
            type = type,
            body = if (type == MessageType.FILE) fileBody(fileName) else null,
            replyToId = replyTo?.id,
            clientId = newClientId()
        )
        val localKey = request.clientId ?: return
        uploads[localKey] = PendingUpload(bytes, fileName, mimeType, request)
        showPending(request, replyTo)
        upload(localKey)
    }

    /**
     * Uploads the file of [localKey], then sends it; a failed upload leaves the bubble FAILED, for Retry.
     * Leaving the chat during "Uploading…" does not lose the message: the upload and the send finish
     * on their own (what they change on a screen that is gone is never shown).
     */
    private fun upload(localKey: String) {
        val file = uploads[localKey] ?: return
        if (!sending.add(localKey)) return
        setSendState(localKey, SendState.SENDING)
        screenModelScope.launch {
            withContext(NonCancellable) {
                var url: String? = null
                try {
                    uploadUseCase.upload(file.bytes, file.fileName, file.mimeType) { response ->
                        when (response) {
                            is RequestState.Success -> url = response.data.data?.url?.takeIf { it.isNotEmpty() }
                            // A 422 on `file` (too large, wrong type) has no field here: its text is the message.
                            is RequestState.Error -> updateState {
                                it.copy(message = response.toErrorDisplay(displayedFields = emptySet()).message.screenErrorKey())
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    sending.remove(localKey)
                }
                val uploaded = url
                if (uploaded == null) {
                    setSendState(localKey, SendState.FAILED)
                    return@withContext
                }
                // The bytes are not needed any more: from here on Retry only sends again.
                uploads.remove(localKey)
                val request = file.request.copy(mediaUrl = uploaded)
                pending[localKey] = request
                updateState {
                    it.copy(items = it.items.map { item ->
                        if (item.localKey == localKey && item.sendState != SendState.SENT) {
                            item.copy(message = item.message.copy(mediaUrl = uploaded))
                        } else item
                    })
                }
                // Sent in this same coroutine: a new one on the screen's scope would not start once it is gone.
                if (sending.add(localKey)) sendPending(localKey, request)
            }
        }
    }

    /**
     * Sends the pending request of [localKey]; a failure leaves the bubble FAILED, for Retry. Leaving
     * the chat right after Send does not cancel it.
     */
    private fun deliver(localKey: String) {
        val request = pending[localKey] ?: return
        if (!sending.add(localKey)) return
        setSendState(localKey, SendState.SENDING)
        screenModelScope.launch {
            withContext(NonCancellable) { sendPending(localKey, request) }
        }
    }

    /** `POST` of [request]; [sending] already holds [localKey]. */
    private suspend fun sendPending(localKey: String, request: SendMessageRequest) {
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

    /** A picked or recorded file and the message it becomes once uploaded. */
    private class PendingUpload(
        val bytes: ByteArray,
        val fileName: String,
        val mimeType: String,
        val request: SendMessageRequest
    )

    companion object {
        const val TYPING_THROTTLE_MS = 3_000L
        const val PEER_TYPING_MS = 5_000L
        const val MAX_CATCH_UP_PAGES = 5
    }
}
