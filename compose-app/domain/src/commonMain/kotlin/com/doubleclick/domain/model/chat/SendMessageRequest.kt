package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** Body of `POST conversations/{userId}/messages`; [clientId] lets a retried send stay one message. */
@Serializable
data class SendMessageRequest(
    val type: MessageType,
    val body: String? = null,
    val mediaUrl: String? = null,
    val replyToId: Long? = null,
    val clientId: String? = null
)
