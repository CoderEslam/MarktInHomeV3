package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/**
 * One chat message. A deleted message keeps its [type], with [body] and [mediaUrl] null.
 * [body] is the text, a file name, a [ContactCard] as JSON, or "lat,lng" for a location.
 */
@Serializable
data class Message(
    val id: Long = 0,
    val conversationId: Long = 0,
    val senderId: Long = 0,
    val type: MessageType = MessageType.UNKNOWN,
    val body: String? = null,
    val mediaUrl: String? = null,
    val replyTo: MessageReply? = null,
    val deleted: Boolean = false,
    /** `yyyy-MM-ddTHH:mm:ss.SSSZ`. */
    val createdAt: String = "",
    /** The id the sender gave the message, to match it with its pending copy. */
    val clientId: String? = null
)
