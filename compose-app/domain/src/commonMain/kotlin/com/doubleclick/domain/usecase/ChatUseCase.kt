package com.doubleclick.domain.usecase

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

class ChatUseCase(private val repo: ChatRepo) {

    suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit) =
        repo.getConversations(page, response)

    suspend fun getUnreadCount(response: (RequestState<ApiBaseResponse<UnreadCount>>) -> Unit) =
        repo.getUnreadCount(response)

    suspend fun getUsers(query: String?, page: Int, response: (RequestState<ApiPagedResponse<ChatUser>>) -> Unit) =
        repo.getUsers(query, page, response)

    suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit) =
        repo.getUser(id, response)

    suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    ) = repo.getMessages(userId, before, after, response)

    suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit) =
        repo.send(userId, request, response)

    suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.markRead(userId, lastMessageId, response)

    suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteMessage(id, response)

    val socketEvents: Flow<ChatSocketEvent> get() = repo.socketEvents

    fun sendTyping(toUserId: Long) = repo.sendTyping(toUserId)

    fun sendRead(userId: Long, lastMessageId: Long) = repo.sendRead(userId, lastMessageId)
}
