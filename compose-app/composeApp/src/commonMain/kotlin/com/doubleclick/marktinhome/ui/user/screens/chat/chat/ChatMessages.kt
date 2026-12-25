package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.Message

// The chat's list rules, kept out of ChatViewModel so they are tested on their own.

/**
 * Adds [incoming] (from REST or the socket, in any order) to the bubbles: a message already shown is
 * updated in place, one whose clientId is a pending bubble's replaces that bubble, and the rest are added.
 * Nothing is ever shown twice, a deleted message stays deleted, and the result is ordered by id with the
 * pending bubbles (not sent yet, or failed) last, in the order they were sent.
 */
fun List<ChatMessageUi>.mergeMessages(incoming: List<Message>): List<ChatMessageUi> {
    if (incoming.isEmpty()) return this
    val sent = LinkedHashMap<Long, ChatMessageUi>()
    val pending = mutableListOf<ChatMessageUi>()
    forEach { if (it.sendState == SendState.SENT) sent[it.message.id] = it else pending += it }
    incoming.forEach { message ->
        if (message.id <= 0) return@forEach
        val shown = sent[message.id]
        if (shown != null) {
            sent[message.id] = shown.copy(message = message.keepDeleted(shown.message))
            return@forEach
        }
        val index = message.clientId?.let { key -> pending.indexOfFirst { it.localKey == key } } ?: -1
        val localKey = if (index >= 0) pending.removeAt(index).localKey else "id:${message.id}"
        sent[message.id] = ChatMessageUi(message, SendState.SENT, localKey)
    }
    return sent.values.sortedBy { it.message.id } + pending
}

/** Shows [messageId] as deleted, and every reply quoting it. */
fun List<ChatMessageUi>.markDeleted(messageId: Long): List<ChatMessageUi> = map { item ->
    val message = item.message
    when {
        item.sendState == SendState.SENT && message.id == messageId -> item.copy(message = message.asDeleted())
        message.replyTo?.id == messageId -> item.copy(message = message.copy(replyTo = message.replyTo?.copy(deleted = true)))
        else -> item
    }
}

/** The id of the newest message the server has (pending bubbles have none). */
fun List<ChatMessageUi>.newestId(): Long? =
    filter { it.sendState == SendState.SENT }.maxOfOrNull { it.message.id }

/** The id of the oldest message shown, to page back from. */
fun List<ChatMessageUi>.oldestId(): Long? =
    filter { it.sendState == SendState.SENT }.minOfOrNull { it.message.id }

private fun Message.asDeleted() = copy(deleted = true, body = null, mediaUrl = null)

/** A newer copy of a message never brings back what was deleted (a page loaded before the delete). */
private fun Message.keepDeleted(shown: Message): Message {
    var message = if (shown.deleted && !deleted) asDeleted() else this
    if (shown.replyTo?.deleted == true && message.replyTo?.deleted == false) {
        message = message.copy(replyTo = message.replyTo?.copy(deleted = true))
    }
    return message
}
