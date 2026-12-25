package com.doubleclick.marktinhome.chat

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessagePage
import com.doubleclick.domain.model.chat.SendMessageRequest
import com.doubleclick.domain.model.chat.UnreadCount
import com.doubleclick.domain.repo.ChatRepo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow

/** Answers every call with the preset result (Loading first, like the real service); [socket] plays the live socket. */
class FakeChatRepo : ChatRepo {

    // The conversations list.
    var conversationsResult: (page: Int) -> RequestState<ApiPagedResponse<Conversation>> =
        { RequestState.Success(ApiPagedResponse()) }
    val conversationsRequests = mutableListOf<Int>()

    /** When set, getConversations waits here (after Loading) so a test can hold a request open. */
    var conversationsGate: CompletableDeferred<Unit>? = null

    override suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit) {
        conversationsRequests += page
        // The result is taken when the request is sent: a held request answers with what was served then.
        val result = conversationsResult(page)
        response(RequestState.Loading)
        conversationsGate?.await()
        response(result)
    }

    var unreadCountResult: RequestState<ApiBaseResponse<UnreadCount>> =
        RequestState.Success(ApiBaseResponse(data = UnreadCount()))

    override suspend fun getUnreadCount(response: (RequestState<ApiBaseResponse<UnreadCount>>) -> Unit) {
        response(RequestState.Loading)
        response(unreadCountResult)
    }

    // The people list.
    var usersResult: (query: String?, page: Int) -> RequestState<ApiPagedResponse<ChatUser>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val usersRequests = mutableListOf<Pair<String?, Int>>()

    override suspend fun getUsers(query: String?, page: Int, response: (RequestState<ApiPagedResponse<ChatUser>>) -> Unit) {
        usersRequests += query to page
        response(RequestState.Loading)
        response(usersResult(query, page))
    }

    var userResult: RequestState<ApiBaseResponse<ChatUser>> = RequestState.Success(ApiBaseResponse(data = ChatUser()))
    val userRequests = mutableListOf<Long>()

    override suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit) {
        userRequests += id
        response(RequestState.Loading)
        response(userResult)
    }

    // The chat: each answer is picked per request.
    var messagesResult: (before: Long?, after: Long?) -> RequestState<ApiBaseResponse<MessagePage>> =
        { _, _ -> RequestState.Success(ApiBaseResponse(data = MessagePage())) }

    /** (before, after) of each history request, in order. */
    val messagesRequests = mutableListOf<Pair<Long?, Long?>>()

    override suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    ) {
        messagesRequests += before to after
        response(RequestState.Loading)
        response(messagesResult(before, after))
    }

    var sendResult: (SendMessageRequest) -> RequestState<ApiBaseResponse<Message>> =
        { RequestState.Success(ApiBaseResponse(data = Message())) }
    val sendRequests = mutableListOf<SendMessageRequest>()

    /** Sends that got their answer (a send cancelled while it waited never does). */
    val sendsAnswered = mutableListOf<SendMessageRequest>()

    /** When set, send waits here (after Loading) so a test can hold a send open. */
    var sendGate: CompletableDeferred<Unit>? = null

    override suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit) {
        sendRequests += request
        response(RequestState.Loading)
        sendGate?.await()
        sendsAnswered += request
        response(sendResult(request))
    }

    var markReadResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val markReadRequests = mutableListOf<Long>()

    override suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        markReadRequests += lastMessageId
        response(RequestState.Loading)
        response(markReadResult)
    }

    var deleteResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val deleteRequests = mutableListOf<Long>()

    override suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleteRequests += id
        response(RequestState.Loading)
        response(deleteResult)
    }

    /** The live socket: a test emits the frames the backend would send. */
    val socket = MutableSharedFlow<ChatSocketEvent>(extraBufferCapacity = 64)

    override val socketEvents = socket

    val typingSent = mutableListOf<Long>()

    override fun sendTyping(toUserId: Long) {
        typingSent += toUserId
    }

    override fun sendRead(userId: Long, lastMessageId: Long) = Unit
}
