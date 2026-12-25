package com.doubleclick.domain.model.chat

import kotlinx.serialization.Serializable

/** Someone to chat with; [lastSeenAt] is null while [online] or before the first visit. */
@Serializable
data class ChatUser(
    val id: Long = 0,
    val name: String = "",
    val imageUrl: String? = null,
    val online: Boolean = false,
    val lastSeenAt: String? = null
)
