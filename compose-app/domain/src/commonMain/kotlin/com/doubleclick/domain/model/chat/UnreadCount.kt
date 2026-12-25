package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** `GET conversations/unread-count`: how many conversations hold at least one unread message. */
@Serializable
data class UnreadCount(
    val conversations: Int = 0
)
