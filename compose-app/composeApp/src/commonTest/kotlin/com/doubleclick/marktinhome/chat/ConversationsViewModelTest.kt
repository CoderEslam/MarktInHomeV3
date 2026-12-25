package com.doubleclick.marktinhome.chat

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.chat.OpenChat
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsState
import com.doubleclick.marktinhome.ui.user.screens.chat.conversations.ConversationsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ConversationsViewModelTest {

    private val repo = FakeChatRepo()
    private val models = TestScreenModels()

    // I am user 1; A, B and C are users 10, 20 and 30, in conversations 100, 200 and 300.
    private val a = conversation(id = 100, peer = 10, lastMessageId = 1001, unread = 0)
    private val b = conversation(id = 200, peer = 20, lastMessageId = 2001, unread = 2)

    @AfterTest
    fun tearDown() {
        OpenChat.peerId.value = null
        models.disposeAll()
        Dispatchers.resetMain()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(): ConversationsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { ConversationsViewModel(ChatUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    private fun TestScope.emit(event: ChatSocketEvent) {
        repo.socket.tryEmit(event)
        runCurrent()
    }

    private fun conversation(id: Long, peer: Long, lastMessageId: Long, unread: Int) = Conversation(
        id = id,
        otherUser = ChatUser(id = peer, name = "User $peer"),
        lastMessage = Message(id = lastMessageId, conversationId = id, senderId = peer, type = MessageType.TEXT, body = "old"),
        unreadCount = unread
    )

    private fun message(id: Long, conversationId: Long, senderId: Long) =
        Message(id = id, conversationId = conversationId, senderId = senderId, type = MessageType.TEXT, body = "new")

    private fun serve(vararg rows: Conversation) {
        repo.conversationsResult = {
            RequestState.Success(ApiPagedResponse(data = rows.toList(), meta = PageMeta(1, 20, rows.size, 1)))
        }
    }

    private fun ConversationsViewModel.row(id: Long) = state.value.items.first { it.id == id }

    @Test
    fun loadsFirstPageOnStart() = runTest {
        assertTrue(ConversationsState().isLoading)
        serve(a, b)
        val vm = open()
        assertEquals(listOf(1), repo.conversationsRequests)
        assertEquals(listOf(100L, 200L), vm.state.value.items.map { it.id })
        assertEquals(false, vm.state.value.isLoading)
    }

    @Test
    fun incomingMessageMovesRowToTopAndCountsUnread() = runTest {
        serve(a, b)
        val vm = open()
        emit(ChatSocketEvent.MessageReceived(message(id = 2002, conversationId = 200, senderId = 20)))
        assertEquals(listOf(200L, 100L), vm.state.value.items.map { it.id })
        assertEquals(3, vm.row(200).unreadCount)
        assertEquals(2002L, vm.row(200).lastMessage?.id)
        assertEquals(listOf(1), repo.conversationsRequests)
    }

    @Test
    fun openChatDoesNotCountUnread() = runTest {
        serve(a, b)
        val vm = open()
        OpenChat.peerId.value = 20
        emit(ChatSocketEvent.MessageReceived(message(id = 2002, conversationId = 200, senderId = 20)))
        assertEquals(listOf(200L, 100L), vm.state.value.items.map { it.id })
        assertEquals(2, vm.row(200).unreadCount)
    }

    @Test
    fun myOwnMessageMovesTheRowButDoesNotCountUnread() = runTest {
        serve(a, b)
        val vm = open()
        emit(ChatSocketEvent.MessageReceived(message(id = 2002, conversationId = 200, senderId = 1)))
        assertEquals(listOf(200L, 100L), vm.state.value.items.map { it.id })
        assertEquals(2, vm.row(200).unreadCount)
    }

    @Test
    fun theSameMessageTwiceIsCountedOnce() = runTest {
        serve(a, b)
        val vm = open()
        val event = ChatSocketEvent.MessageReceived(message(id = 2002, conversationId = 200, senderId = 20))
        emit(event)
        emit(event)
        assertEquals(2, vm.state.value.items.size)
        assertEquals(3, vm.row(200).unreadCount)
    }

    @Test
    fun unknownConversationReloadsFirstPage() = runTest {
        serve(a, b)
        val vm = open()
        val c = conversation(id = 300, peer = 30, lastMessageId = 3001, unread = 1)
        serve(c, a, b)
        emit(ChatSocketEvent.MessageReceived(message(id = 3001, conversationId = 300, senderId = 30)))
        assertEquals(listOf(1, 1), repo.conversationsRequests)
        assertEquals(listOf(300L, 100L, 200L), vm.state.value.items.map { it.id })
    }

    @Test
    fun readByMeClearsTheUnreadCountAndReadByThePeerIsIgnored() = runTest {
        serve(a, b)
        val vm = open()
        emit(ChatSocketEvent.Read(conversationId = 200, userId = 20, lastMessageId = 2001))
        assertEquals(2, vm.row(200).unreadCount)

        emit(ChatSocketEvent.Read(conversationId = 200, userId = 1, lastMessageId = 2001))
        assertEquals(0, vm.row(200).unreadCount)
    }

    @Test
    fun presenceUpdatesOnlineDot() = runTest {
        serve(a, b)
        val vm = open()
        emit(ChatSocketEvent.Presence(userId = 20, online = true, lastSeenAt = null))
        assertEquals(true, vm.row(200).otherUser.online)
        assertEquals(false, vm.row(100).otherUser.online)

        emit(ChatSocketEvent.Presence(userId = 20, online = false, lastSeenAt = "2026-12-25T10:05:00.000Z"))
        assertEquals(false, vm.row(200).otherUser.online)
        assertEquals("2026-12-25T10:05:00.000Z", vm.row(200).otherUser.lastSeenAt)
    }

    @Test
    fun deletingTheLastMessageMarksItDeleted() = runTest {
        serve(a, b)
        val vm = open()
        emit(ChatSocketEvent.MessageDeleted(conversationId = 200, messageId = 1))
        assertEquals(false, vm.row(200).lastMessage?.deleted)

        emit(ChatSocketEvent.MessageDeleted(conversationId = 200, messageId = 2001))
        assertEquals(true, vm.row(200).lastMessage?.deleted)
        assertEquals(null, vm.row(200).lastMessage?.body)
    }

    @Test
    fun connectedReloadsTheFirstPage() = runTest {
        serve(a, b)
        val vm = open()
        serve(b.copy(unreadCount = 5), a)
        emit(ChatSocketEvent.Connected)
        assertEquals(listOf(1, 1), repo.conversationsRequests)
        assertEquals(listOf(200L, 100L), vm.state.value.items.map { it.id })
        assertEquals(5, vm.row(200).unreadCount)
    }

    @Test
    fun aFailedRefreshIsShownOnceNotAgainOnEverySocketChange() = runTest {
        serve(a, b)
        val vm = open()
        repo.conversationsResult = { RequestState.Error("boom") }
        vm.onEvent(ConversationsEvent.Refresh)
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)

        vm.onEvent(ConversationsEvent.ClearMessage)
        runCurrent()
        emit(ChatSocketEvent.Presence(userId = 20, online = true, lastSeenAt = null))
        emit(ChatSocketEvent.Read(conversationId = 200, userId = 1, lastMessageId = 2001))
        assertEquals("", vm.state.value.message)
        assertEquals(2, vm.state.value.items.size)
    }

    @Test
    fun aMessageDuringARefreshReloadsSoTheStaleResponseCannotWin() = runTest {
        serve(a, b)
        val vm = open()
        // The refresh in flight was sent before the message: its answer is stale.
        val gate = CompletableDeferred<Unit>()
        repo.conversationsGate = gate
        vm.onEvent(ConversationsEvent.Refresh)
        runCurrent()
        assertEquals(listOf(1, 1), repo.conversationsRequests)

        val newest = b.copy(
            lastMessage = message(id = 2002, conversationId = 200, senderId = 20),
            unreadCount = 3
        )
        serve(newest, a)
        emit(ChatSocketEvent.MessageReceived(message(id = 2002, conversationId = 200, senderId = 20)))
        assertEquals(listOf(1, 1, 1), repo.conversationsRequests)

        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf(200L, 100L), vm.state.value.items.map { it.id })
        assertEquals(3, vm.row(200).unreadCount)
        assertEquals(2002L, vm.row(200).lastMessage?.id)
    }

    @Test
    fun theReloadOnReconnectIsSilentButAPullShowsTheSpinner() = runTest {
        serve(a, b)
        val vm = open()
        val gate = CompletableDeferred<Unit>()
        repo.conversationsGate = gate
        emit(ChatSocketEvent.Connected)
        assertEquals(listOf(1, 1), repo.conversationsRequests)
        assertEquals(false, vm.state.value.isRefreshing)
        assertEquals(false, vm.state.value.showSkeleton)
        assertEquals(2, vm.state.value.items.size)
        gate.complete(Unit)
        runCurrent()

        val pull = CompletableDeferred<Unit>()
        repo.conversationsGate = pull
        vm.onEvent(ConversationsEvent.Refresh)
        runCurrent()
        assertTrue(vm.state.value.isRefreshing)
        pull.complete(Unit)
        runCurrent()
        assertEquals(false, vm.state.value.isRefreshing)
    }
}
