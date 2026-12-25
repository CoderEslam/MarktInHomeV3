package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessagePage
import com.doubleclick.domain.model.chat.ReadRequest
import com.doubleclick.domain.model.chat.SendMessageRequest
import com.doubleclick.domain.model.chat.UnreadCount
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

private const val PER_PAGE = 20
private const val MESSAGES_PER_PAGE = 30

class ChatApiService(private val client: HttpClient) {

    suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<Conversation>>(Constants.CONVERSATIONS) {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getUnreadCount(response: (RequestState<ApiBaseResponse<UnreadCount>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<UnreadCount>>(Constants.UNREAD_COUNT))
    }

    suspend fun getUsers(query: String?, page: Int, response: (RequestState<ApiPagedResponse<ChatUser>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<ChatUser>>(Constants.USERS) {
            // parameter() skips nulls: no query means everyone.
            parameter("query", query?.trim()?.ifEmpty { null })
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<ChatUser>>("${Constants.USERS}/$id"))
    }

    suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<MessagePage>>("${Constants.CONVERSATIONS}/$userId/messages") {
            parameter("before", before)
            parameter("after", after)
            parameter("limit", MESSAGES_PER_PAGE)
        })
    }

    suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<SendMessageRequest, ApiBaseResponse<Message>>(
                "${Constants.CONVERSATIONS}/$userId/messages",
                request
            )
        )
    }

    suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<ReadRequest, ApiBaseResponse<Unit?>>(
                "${Constants.CONVERSATIONS}/$userId/read",
                ReadRequest(lastMessageId)
            )
        )
    }

    suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.MESSAGES}/$id"))
    }
}
