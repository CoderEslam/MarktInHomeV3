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
import kotlinx.coroutines.flow.MutableSharedFlow

/** Answers every call with the preset result (Loading first, like the real service); [socket] plays the live socket. */
class FakeChatRepo : ChatRepo {

    // The conversations list.
    var conversationsResult: (page: Int) -> RequestState<ApiPagedResponse<Conversation>> =
        { RequestState.Success(ApiPagedResponse()) }
    val conversationsRequests = mutableListOf<Int>()

    override suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit) {
        conversationsRequests += page
        response(RequestState.Loading)
        response(conversationsResult(page))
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

    override suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit) {
        response(RequestState.Loading)
        response(userResult)
    }

    var messagesResult: RequestState<ApiBaseResponse<MessagePage>> = RequestState.Success(ApiBaseResponse(data = MessagePage()))

    override suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(messagesResult)
    }

    var sendResult: RequestState<ApiBaseResponse<Message>> = RequestState.Success(ApiBaseResponse(data = Message()))

    override suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit) {
        response(RequestState.Loading)
        response(sendResult)
    }

    override suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(RequestState.Success(ApiBaseResponse()))
    }

    override suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(RequestState.Success(ApiBaseResponse()))
    }

    /** The live socket: a test emits the frames the backend would send. */
    val socket = MutableSharedFlow<ChatSocketEvent>(extraBufferCapacity = 64)

    override val socketEvents = socket

    override fun sendTyping(toUserId: Long) = Unit

    override fun sendRead(userId: Long, lastMessageId: Long) = Unit
}
