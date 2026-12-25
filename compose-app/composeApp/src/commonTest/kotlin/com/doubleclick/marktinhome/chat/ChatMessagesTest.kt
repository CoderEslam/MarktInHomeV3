package com.doubleclick.marktinhome.chat

import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageReply
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatMessageUi
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.SendState
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.markDeleted
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.mergeMessages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatMessagesTest {

    private fun message(id: Long, clientId: String? = null, body: String? = "m$id", deleted: Boolean = false) =
        Message(id = id, senderId = 1, type = MessageType.TEXT, body = body, deleted = deleted, clientId = clientId)

    private fun sent(id: Long) = ChatMessageUi(message(id), SendState.SENT, "id:$id")

    private fun pending(key: String, state: SendState = SendState.SENDING) =
        ChatMessageUi(Message(senderId = 1, type = MessageType.TEXT, body = key, clientId = key), state, key)

    @Test
    fun ordersByIdWithPendingLast() {
        val items = listOf(sent(5), pending("a"), pending("b", SendState.FAILED))
            .mergeMessages(listOf(message(9), message(2), message(7)))
        assertEquals(listOf("id:2", "id:5", "id:7", "id:9", "a", "b"), items.map { it.localKey })
    }

    @Test
    fun neverDuplicatesWhateverTheOrder() {
        val once = listOf(sent(1)).mergeMessages(listOf(message(2), message(1), message(2)))
        assertEquals(listOf(1L, 2L), once.map { it.message.id })
        assertEquals(once, once.mergeMessages(listOf(message(2), message(1))))
    }

    @Test
    fun aMatchingClientIdReplacesThePendingBubbleAndKeepsItsKey() {
        val items = listOf(sent(1), pending("a"), pending("b"))
            .mergeMessages(listOf(message(3, clientId = "b")))
        assertEquals(listOf("id:1", "b", "a"), items.map { it.localKey })
        assertEquals(SendState.SENT, items[1].sendState)
        assertEquals(3L, items[1].message.id)
        // Its copy from the other source (REST or socket) is the same message.
        assertEquals(items, items.mergeMessages(listOf(message(3, clientId = "b"))))
    }

    @Test
    fun aDeletedFlagIsNeverUnset() {
        val items = listOf(sent(1), sent(2)).markDeleted(2)
            .mergeMessages(listOf(message(2), message(1)))
        val deleted = items.single { it.message.id == 2L }.message
        assertTrue(deleted.deleted)
        assertNull(deleted.body)
    }

    @Test
    fun deletingQuotesTheReplyAsDeleted() {
        val reply = ChatMessageUi(
            message(3).copy(replyTo = MessageReply(id = 2, senderId = 1, type = MessageType.TEXT, preview = "m2")),
            SendState.SENT,
            "id:3"
        )
        val items = listOf(sent(2), reply).markDeleted(2)
        assertEquals(true, items[1].message.replyTo?.deleted)
    }
}
