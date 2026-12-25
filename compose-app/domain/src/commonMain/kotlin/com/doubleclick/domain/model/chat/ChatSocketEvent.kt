package com.doubleclick.domain.model.chat

/** What the live chat socket reports. */
sealed interface ChatSocketEvent {

    /** The socket is open; anything missed while it was down must be loaded again. */
    data object Connected : ChatSocketEvent

    data object Disconnected : ChatSocketEvent

    /** A new message in one of my conversations (mine too, sent from any device). */
    data class MessageReceived(val message: Message) : ChatSocketEvent

    data class MessageDeleted(val conversationId: Long, val messageId: Long) : ChatSocketEvent

    /** [userId] has read [conversationId] up to [lastMessageId]; when it is me, my unread count there is 0. */
    data class Read(val conversationId: Long, val userId: Long, val lastMessageId: Long) : ChatSocketEvent

    data class Typing(val fromUserId: Long) : ChatSocketEvent

    data class Presence(val userId: Long, val online: Boolean, val lastSeenAt: String?) : ChatSocketEvent
}
