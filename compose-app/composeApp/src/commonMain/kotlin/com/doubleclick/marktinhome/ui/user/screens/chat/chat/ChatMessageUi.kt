package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.Message

/**
 * One bubble of the chat. [localKey] is the clientId for a message sent from here (it stays the same
 * once the server's copy replaces the pending one, so the bubble keeps its place in the list) and
 * `"id:<id>"` for any other message.
 */
data class ChatMessageUi(
    val message: Message,
    val sendState: SendState,
    val localKey: String
)

enum class SendState { SENT, SENDING, FAILED }
