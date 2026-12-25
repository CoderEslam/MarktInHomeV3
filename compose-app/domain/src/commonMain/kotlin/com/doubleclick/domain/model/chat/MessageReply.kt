package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** The message a [Message] answers, as a short preview ("Photo", the text...). */
@Serializable
data class MessageReply(
    val id: Long = 0,
    val senderId: Long = 0,
    val type: MessageType = MessageType.UNKNOWN,
    val preview: String? = null,
    val deleted: Boolean = false
)
