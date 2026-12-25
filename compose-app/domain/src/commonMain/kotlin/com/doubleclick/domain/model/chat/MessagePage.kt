package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/**
 * A page of `GET conversations/{userId}/messages`: [messages] are oldest first, and [hasMore] refers
 * to the direction that was paged (`before` or `after`). [otherLastReadMessageId] is how far the other
 * person has read (null: nothing yet).
 */
@Serializable
data class MessagePage(
    val messages: List<Message> = emptyList(),
    val hasMore: Boolean = false,
    val otherLastReadMessageId: Long? = null
)
