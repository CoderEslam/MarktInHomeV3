package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Message

data class ChatState(
    val myId: Long = 0,
    val peer: ChatUser? = null,
    /** Oldest first, the pending bubbles last. */
    val items: List<ChatMessageUi> = emptyList(),
    // True from the start, so the first frame shows the loading view rather than an empty chat.
    val isLoading: Boolean = true,
    val isLoadingOlder: Boolean = false,
    /** There are older messages to page back to. */
    val hasMore: Boolean = false,
    val error: String = "",
    val loadOlderError: String = "",
    val message: String = "",
    val input: String = "",
    val replyTo: Message? = null,
    val peerTyping: Boolean = false,
    /** How far the peer has read: my messages up to it show the double ticks. */
    val peerLastReadId: Long? = null
) {
    fun isMine(message: Message): Boolean = message.senderId == myId

    fun isSeen(message: Message): Boolean = peerLastReadId?.let { message.id in 1..it } == true
}
