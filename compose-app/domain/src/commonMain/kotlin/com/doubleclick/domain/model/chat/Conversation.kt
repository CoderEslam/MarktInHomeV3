package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** A row of the conversations list: the other person, the newest message and my unread count. */
@Serializable
data class Conversation(
    val id: Long = 0,
    val otherUser: ChatUser = ChatUser(),
    val lastMessage: Message? = null,
    val unreadCount: Int = 0,
    val lastMessageAt: String? = null
)
