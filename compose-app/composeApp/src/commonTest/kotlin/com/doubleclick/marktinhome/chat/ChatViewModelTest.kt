package com.doubleclick.marktinhome.chat

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessagePage
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.core.media.PickedFile
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatState
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.SendState
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {

    // I am user 1, chatting with user 2 in conversation 50.
    private val repo = FakeChatRepo().apply {
        userResult = RequestState.Success(ApiBaseResponse(data = ChatUser(id = PEER, name = "Seller")))
    }
    private val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = ME, name = "Me")) }
    private val uploadRepo = FakeUploadRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        OpenChat.peerId.value = null
        models.disposeAll()
        Dispatchers.resetMain()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(opened: Boolean = true): ChatViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { ChatViewModel(ChatUseCase(repo), UploadUseCase(uploadRepo), settings, PEER) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        if (opened) {
            vm.onEvent(ChatEvent.Opened)
            runCurrent()
        }
        return vm
    }

    private fun TestScope.emit(event: ChatSocketEvent) {
        repo.socket.tryEmit(event)
        runCurrent()
    }

    /** The newest page is [messages]; older and newer pages are empty unless a test serves them. */
    private fun serveNewest(vararg messages: Message, hasMore: Boolean = false, otherLastRead: Long? = null) {
        repo.messagesResult = { before, after ->
            if (before == null && after == null) page(messages.toList(), hasMore, otherLastRead) else page(emptyList())
        }
    }

    private fun page(messages: List<Message>, hasMore: Boolean = false, otherLastRead: Long? = null) =
        RequestState.Success(ApiBaseResponse(data = MessagePage(messages, hasMore, otherLastRead)))

    private fun message(id: Long, from: Long = PEER, clientId: String? = null, body: String = "m$id") =
        Message(
            id = id,
            conversationId = CONVERSATION,
            senderId = from,
            type = MessageType.TEXT,
            body = body,
            createdAt = "2026-12-25T10:00:00.000Z",
            clientId = clientId
        )

    /** The server's answer to a send: the message with the request's clientId. */
    private fun echoSends(firstId: Long = 100) {
        var next = firstId
        repo.sendResult = { request ->
            RequestState.Success(ApiBaseResponse(data = message(next++, from = ME, clientId = request.clientId, body = request.body.orEmpty())))
        }
    }

    private fun ChatViewModel.ids() = state.value.items.map { it.message.id }

    @Test
    fun startsLoadingAndLoadsPeerAndNewestPage() = runTest {
        assertTrue(ChatState().isLoading)
        serveNewest(message(1), message(2, from = ME), hasMore = true, otherLastRead = 2)
        val vm = open()
        assertEquals(listOf(PEER), repo.userRequests)
        assertEquals(listOf<Pair<Long?, Long?>>(null to null), repo.messagesRequests)
        assertEquals("Seller", vm.state.value.peer?.name)
        assertEquals(listOf(1L, 2L), vm.ids())
        assertEquals(listOf("id:1", "id:2"), vm.state.value.items.map { it.localKey })
        assertFalse(vm.state.value.isLoading)
        assertTrue(vm.state.value.hasMore)
        assertEquals(2L, vm.state.value.peerLastReadId)
    }

    @Test
    fun sendShowsPendingThenSent() = runTest {
        val vm = open()
        echoSends(firstId = 5)
        repo.sendGate = CompletableDeferred()
        vm.onEvent(ChatEvent.InputChanged("  hi  "))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()

        val pending = vm.state.value.items.single()
        assertEquals(SendState.SENDING, pending.sendState)
        assertEquals("hi", pending.message.body)
        assertEquals(ME, pending.message.senderId)
        assertEquals("", vm.state.value.input)

        repo.sendGate!!.complete(Unit)
        runCurrent()
        val request = repo.sendRequests.single()
        assertEquals(MessageType.TEXT, request.type)
        assertEquals("hi", request.body)
        val sent = vm.state.value.items.single()
        assertEquals(SendState.SENT, sent.sendState)
        assertEquals(5L, sent.message.id)
        assertEquals(request.clientId, sent.localKey)

        // Nothing to send: no request, no bubble.
        vm.onEvent(ChatEvent.InputChanged("   "))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()
        assertEquals(1, repo.sendRequests.size)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun retryReusesClientId() = runTest {
        val vm = open()
        repo.sendResult = { RequestState.Error("offline") }
        vm.onEvent(ChatEvent.InputChanged("hello"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()
        val failed = vm.state.value.items.single()
        assertEquals(SendState.FAILED, failed.sendState)

        echoSends(firstId = 9)
        repo.sendGate = CompletableDeferred()
        vm.onEvent(ChatEvent.Retry(failed.localKey))
        runCurrent()
        assertEquals(SendState.SENDING, vm.state.value.items.single().sendState)
        repo.sendGate!!.complete(Unit)
        runCurrent()

        assertEquals(2, repo.sendRequests.size)
        assertEquals(repo.sendRequests[0], repo.sendRequests[1])
        assertEquals(failed.localKey, repo.sendRequests[1].clientId)
        val sent = vm.state.value.items.single()
        assertEquals(SendState.SENT, sent.sendState)
        assertEquals(9L, sent.message.id)
    }

    @Test
    fun socketEchoAndResponseShowOnce() = runTest {
        serveNewest(message(1))
        val vm = open()
        echoSends(firstId = 5)

        // The socket's copy arrives while the send is still waiting for its response.
        repo.sendGate = CompletableDeferred()
        vm.onEvent(ChatEvent.InputChanged("first"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()
        val firstKey = repo.sendRequests.single().clientId
        emit(ChatSocketEvent.MessageReceived(message(5, from = ME, clientId = firstKey, body = "first")))
        assertEquals(listOf(1L, 5L), vm.ids())
        repo.sendGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L, 5L), vm.ids())

        // The response first, then the socket's copy.
        repo.sendGate = null
        vm.onEvent(ChatEvent.InputChanged("second"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()
        val secondKey = repo.sendRequests[1].clientId
        emit(ChatSocketEvent.MessageReceived(message(6, from = ME, clientId = secondKey, body = "second")))

        assertEquals(listOf(1L, 5L, 6L), vm.ids())
        assertEquals(listOf("id:1", firstKey, secondKey), vm.state.value.items.map { it.localKey })
        assertTrue(vm.state.value.items.all { it.sendState == SendState.SENT })
    }

    @Test
    fun reconnectFetchesMissedMessages() = runTest {
        val history = (1L..10L).map { message(it) }.toTypedArray()
        serveNewest(*history)
        val vm = open()
        // Two pages were missed (Ruling 4: `after` again while hasMore).
        repo.messagesResult = { before, after ->
            when {
                after == 10L -> page(listOf(message(11), message(12)), hasMore = true)
                after == 12L -> page(listOf(message(13)), hasMore = false)
                before == null && after == null -> page(history.toList() + listOf(message(11), message(12), message(13)))
                else -> page(emptyList())
            }
        }
        repo.userRequests.clear()
        repo.messagesRequests.clear()

        emit(ChatSocketEvent.Connected)

        assertTrue(repo.messagesRequests.containsAll(listOf<Pair<Long?, Long?>>(null to 10L, null to 12L, null to null)))
        assertEquals((1L..13L).toList(), vm.ids())
        // Ruling 5: the peer again too (presence may have changed while away).
        assertEquals(listOf(PEER), repo.userRequests)
    }

    @Test
    fun reconnectStopsAfterFivePages() = runTest {
        serveNewest(message(1))
        val vm = open()
        // Far more was missed than 5 pages: the newest page is 100..102, with a gap before it.
        repo.messagesResult = { _, after ->
            if (after != null) page(listOf(message(after + 1)), hasMore = true)
            else page(listOf(message(100), message(101), message(102)), hasMore = true)
        }
        repo.messagesRequests.clear()

        emit(ChatSocketEvent.Connected)

        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), repo.messagesRequests.mapNotNull { it.second })
        // No hidden gap between the catch-up pages and the newest one: the list starts again from the
        // newest page, and the older messages load when scrolled to.
        assertEquals(listOf(100L, 101L, 102L), vm.ids())
        assertTrue(vm.state.value.hasMore)
        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertTrue(repo.messagesRequests.contains(100L to null))
    }

    @Test
    fun reconnectCapKeepsUnsentBubbles() = runTest {
        serveNewest(message(1))
        val vm = open()
        repo.sendResult = { RequestState.Error("offline") }
        vm.onEvent(ChatEvent.InputChanged("later"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()
        repo.messagesResult = { _, after ->
            if (after != null) page(listOf(message(after + 1)), hasMore = true) else page(listOf(message(100)), hasMore = true)
        }

        emit(ChatSocketEvent.Connected)

        assertEquals(listOf(100L, 0L), vm.ids())
        assertEquals(SendState.FAILED, vm.state.value.items.last().sendState)
    }

    @Test
    fun aSendLeftBehindStillReachesTheServer() = runTest {
        val vm = open()
        echoSends(firstId = 5)
        repo.sendGate = CompletableDeferred()
        vm.onEvent(ChatEvent.InputChanged("bye"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()

        // Back right after Send: Voyager disposes the model and cancels its scope.
        models.disposeAll()
        runCurrent()
        repo.sendGate!!.complete(Unit)
        runCurrent()

        assertEquals("bye", repo.sendsAnswered.single().body)
    }

    @Test
    fun anUploadLeftBehindIsStillSent() = runTest {
        val vm = open()
        echoSends(firstId = 5)
        uploadRepo.gate = CompletableDeferred()
        vm.onEvent(ChatEvent.SendFile(PickedFile(ByteArray(10), "a.pdf", "application/pdf"), MessageType.FILE))
        runCurrent()
        assertEquals(1, uploadRepo.uploads.size)

        // Back while "Uploading…".
        models.disposeAll()
        runCurrent()
        uploadRepo.gate!!.complete(Unit)
        runCurrent()

        val sent = repo.sendsAnswered.single()
        assertEquals(MessageType.FILE, sent.type)
        assertEquals("/files/2026/12/a.png", sent.mediaUrl)
        assertEquals("a.pdf", sent.body)
    }

    @Test
    fun aFailedMarkReadIsRetriedOnTheNextTrigger() = runTest {
        repo.markReadResult = RequestState.Error("offline")
        serveNewest(message(1))
        val vm = open()
        assertEquals(listOf(1L), repo.markReadRequests)

        repo.markReadResult = RequestState.Success(ApiBaseResponse())
        vm.onEvent(ChatEvent.Closed)
        vm.onEvent(ChatEvent.Opened)
        runCurrent()
        assertEquals(listOf(1L, 1L), repo.markReadRequests)

        // Done once it succeeded.
        vm.onEvent(ChatEvent.Closed)
        vm.onEvent(ChatEvent.Opened)
        runCurrent()
        assertEquals(listOf(1L, 1L), repo.markReadRequests)
    }

    @Test
    fun reconnectKeepsDeletedFlags() = runTest {
        serveNewest(message(1), message(2))
        val vm = open()
        emit(ChatSocketEvent.MessageDeleted(CONVERSATION, 2))
        // A stale newest page still has 2 as it was: it stays deleted.
        emit(ChatSocketEvent.Connected)

        val deleted = vm.state.value.items.single { it.message.id == 2L }.message
        assertTrue(deleted.deleted)
        assertNull(deleted.body)
    }

    @Test
    fun peerTypingClearsAfter5s() = runTest {
        val vm = open()
        emit(ChatSocketEvent.Typing(fromUserId = PEER))
        assertTrue(vm.state.value.peerTyping)

        // A newer typing frame extends the window.
        advanceTimeBy(4_000)
        emit(ChatSocketEvent.Typing(fromUserId = PEER))
        advanceTimeBy(4_000)
        runCurrent()
        assertTrue(vm.state.value.peerTyping)

        advanceTimeBy(1_001)
        runCurrent()
        assertFalse(vm.state.value.peerTyping)

        // Someone else typing is not shown; the peer's message ends it.
        emit(ChatSocketEvent.Typing(fromUserId = 99))
        assertFalse(vm.state.value.peerTyping)
        emit(ChatSocketEvent.Typing(fromUserId = PEER))
        emit(ChatSocketEvent.MessageReceived(message(3)))
        assertFalse(vm.state.value.peerTyping)
    }

    @Test
    fun typingSentAtMostEvery3s() = runTest {
        val vm = open()
        repeat(5) {
            vm.onEvent(ChatEvent.InputChanged("h".repeat(it + 1)))
            advanceTimeBy(200)
        }
        runCurrent()
        assertEquals(listOf(PEER), repo.typingSent)

        advanceTimeBy(3_000)
        runCurrent()
        vm.onEvent(ChatEvent.InputChanged("hello"))
        assertEquals(listOf(PEER, PEER), repo.typingSent)
    }

    @Test
    fun markReadOncePerNewPeerMessage() = runTest {
        serveNewest(message(1), message(2, from = ME))
        val vm = open(opened = false)
        // Not on screen yet: nothing is read.
        assertEquals(emptyList(), repo.markReadRequests)

        vm.onEvent(ChatEvent.Opened)
        runCurrent()
        assertEquals(listOf(1L), repo.markReadRequests)
        assertEquals(PEER, OpenChat.peerId.value)

        emit(ChatSocketEvent.MessageReceived(message(3, from = ME)))
        emit(ChatSocketEvent.MessageReceived(message(4)))
        emit(ChatSocketEvent.MessageReceived(message(4)))
        assertEquals(listOf(1L, 4L), repo.markReadRequests)

        // In the background: read only once back.
        vm.onEvent(ChatEvent.Closed)
        assertNull(OpenChat.peerId.value)
        emit(ChatSocketEvent.MessageReceived(message(5)))
        assertEquals(listOf(1L, 4L), repo.markReadRequests)
        vm.onEvent(ChatEvent.Opened)
        runCurrent()
        assertEquals(listOf(1L, 4L, 5L), repo.markReadRequests)
    }

    @Test
    fun closedClearsOpenChatOnlyWhenItStillHoldsThisPeer() = runTest {
        val vm = open()
        assertEquals(PEER, OpenChat.peerId.value)
        OpenChat.peerId.value = 99
        vm.onEvent(ChatEvent.Closed)
        assertEquals(99L, OpenChat.peerId.value)
    }

    @Test
    fun peerReadMovesTicksForwardOnly() = runTest {
        serveNewest(message(3, from = ME), otherLastRead = 2)
        val vm = open()
        assertEquals(2L, vm.state.value.peerLastReadId)

        emit(ChatSocketEvent.Read(CONVERSATION, userId = PEER, lastMessageId = 5))
        emit(ChatSocketEvent.Read(CONVERSATION, userId = PEER, lastMessageId = 4))
        // My own read (every send makes one) is not the peer's.
        emit(ChatSocketEvent.Read(CONVERSATION, userId = ME, lastMessageId = 9))
        assertEquals(5L, vm.state.value.peerLastReadId)
    }

    @Test
    fun deleteMarksBubbleDeleted() = runTest {
        serveNewest(message(7, from = ME), message(8))
        val vm = open()

        vm.onEvent(ChatEvent.Delete(7))
        runCurrent()
        assertEquals(listOf(7L), repo.deleteRequests)
        val mine = vm.state.value.items.single { it.message.id == 7L }.message
        assertTrue(mine.deleted)
        assertNull(mine.body)

        // The peer deleting theirs comes through the socket.
        emit(ChatSocketEvent.MessageDeleted(CONVERSATION, 8))
        assertTrue(vm.state.value.items.single { it.message.id == 8L }.message.deleted)
    }

    @Test
    fun replySendsReplyToIdAndQuotesIt() = runTest {
        serveNewest(message(4, body = "question"))
        val vm = open()
        echoSends(firstId = 5)
        val original = vm.state.value.items.single().message

        vm.onEvent(ChatEvent.ReplyTo(original))
        runCurrent()
        assertEquals(original, vm.state.value.replyTo)
        // The pending bubble quotes it until the server's copy (with its own quote) replaces it.
        repo.sendGate = CompletableDeferred()
        vm.onEvent(ChatEvent.InputChanged("answer"))
        vm.onEvent(ChatEvent.SendText)
        runCurrent()

        assertNull(vm.state.value.replyTo)
        val quoted = vm.state.value.items.last().message.replyTo
        assertEquals(4L, quoted?.id)
        assertEquals("question", quoted?.preview)
        assertEquals(4L, repo.sendRequests.single().replyToId)
        repo.sendGate!!.complete(Unit)
        runCurrent()

        vm.onEvent(ChatEvent.ReplyTo(original))
        vm.onEvent(ChatEvent.CancelReply)
        runCurrent()
        assertNull(vm.state.value.replyTo)
    }

    @Test
    fun loadOlderPrependsWithoutDuplicates() = runTest {
        val newest = (11L..20L).map { message(it) }
        repo.messagesResult = { before, after ->
            when {
                before == 11L -> page((5L..11L).map { message(it) }, hasMore = false)
                before == null && after == null -> page(newest, hasMore = true)
                else -> page(emptyList())
            }
        }
        val vm = open()

        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()

        assertTrue(repo.messagesRequests.contains(11L to null))
        assertEquals((5L..20L).toList(), vm.ids())
        assertFalse(vm.state.value.isLoadingOlder)
        assertFalse(vm.state.value.hasMore)
    }

    @Test
    fun loadOlderFailureWaitsForRetry() = runTest {
        repo.messagesResult = { before, _ ->
            if (before == null) page(listOf(message(11)), hasMore = true) else RequestState.Error("offline")
        }
        val vm = open()
        vm.onEvent(ChatEvent.LoadOlder)
        runCurrent()
        assertTrue(vm.state.value.loadOlderError.isNotEmpty())
        assertTrue(vm.state.value.hasMore)
    }

    private companion object {
        const val ME = 1L
        const val PEER = 2L
        const val CONVERSATION = 50L
    }
}
