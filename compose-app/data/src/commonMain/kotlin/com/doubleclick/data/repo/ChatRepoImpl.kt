package com.doubleclick.data.repo

import com.doubleclick.data.ChatSocket
import com.doubleclick.data.remote.ChatApiService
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
import kotlinx.coroutines.flow.Flow

class ChatRepoImpl(private val apiService: ChatApiService, private val chatSocket: ChatSocket) : ChatRepo {

    override suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit) =
        apiService.getConversations(page, response)

    override suspend fun getUnreadCount(response: (RequestState<ApiBaseResponse<UnreadCount>>) -> Unit) =
        apiService.getUnreadCount(response)

    override suspend fun getUsers(query: String?, page: Int, response: (RequestState<ApiPagedResponse<ChatUser>>) -> Unit) =
        apiService.getUsers(query, page, response)

    override suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit) =
        apiService.getUser(id, response)

    override suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    ) = apiService.getMessages(userId, before, after, response)

    override suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit) =
        apiService.send(userId, request, response)

    override suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.markRead(userId, lastMessageId, response)

    override suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteMessage(id, response)

    override val socketEvents: Flow<ChatSocketEvent> get() = chatSocket.events

    override fun sendTyping(toUserId: Long) = chatSocket.sendTyping(toUserId)

    override fun sendRead(userId: Long, lastMessageId: Long) = chatSocket.sendRead(userId, lastMessageId)
}
