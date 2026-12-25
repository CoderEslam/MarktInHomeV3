package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** Body of `POST conversations/{userId}/read`. */
@Serializable
data class ReadRequest(
    val lastMessageId: Long
)
