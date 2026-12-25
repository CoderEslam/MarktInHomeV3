package com.doubleclick.domain.repo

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
import kotlinx.coroutines.flow.Flow

/** Every `{userId}` is the other person of the conversation. */
interface ChatRepo {
    /** My conversations, the newest message first. */
    suspend fun getConversations(page: Int, response: (RequestState<ApiPagedResponse<Conversation>>) -> Unit)

    suspend fun getUnreadCount(response: (RequestState<ApiBaseResponse<UnreadCount>>) -> Unit)

    /** People to chat with; everyone when [query] is null or blank. */
    suspend fun getUsers(query: String?, page: Int, response: (RequestState<ApiPagedResponse<ChatUser>>) -> Unit)

    suspend fun getUser(id: Long, response: (RequestState<ApiBaseResponse<ChatUser>>) -> Unit)

    /** The newest page when [before] and [after] are null; otherwise the page older than [before] or newer than [after]. */
    suspend fun getMessages(
        userId: Long,
        before: Long?,
        after: Long?,
        response: (RequestState<ApiBaseResponse<MessagePage>>) -> Unit
    )

    suspend fun send(userId: Long, request: SendMessageRequest, response: (RequestState<ApiBaseResponse<Message>>) -> Unit)

    suspend fun markRead(userId: Long, lastMessageId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    /** Only my own messages; it stays in the chat as "This message was deleted". */
    suspend fun deleteMessage(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    /** The live socket's events, while the app is in the foreground. */
    val socketEvents: Flow<ChatSocketEvent>

    /** Dropped while the socket is down. */
    fun sendTyping(toUserId: Long)

    /** Dropped while the socket is down. */
    fun sendRead(userId: Long, lastMessageId: Long)
}
