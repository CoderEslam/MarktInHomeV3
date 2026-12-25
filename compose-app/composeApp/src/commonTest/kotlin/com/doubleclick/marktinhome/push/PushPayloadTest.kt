package com.doubleclick.marktinhome.push

import com.doubleclick.domain.notification.ChatPush
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.domain.notification.PushPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PushPayloadTest {

    @Test
    fun parsesChatAndOrder() {
        // The data the backend's ChatPushListener sends.
        val chat = PushPayload.parse(
            mapOf(
                "category" to "CHAT",
                "action" to "new_message",
                "conversation_id" to "12",
                "sender_id" to "5",
                "sender_name" to "Ana",
                "message_id" to "99"
            )
        )
        assertEquals(ChatPush(senderId = 5, senderName = "Ana", conversationId = 12, messageId = 99), chat)

        // OrderPushListener: a new order for the seller, a decision for the buyer.
        val newOrder = PushPayload.parse(
            mapOf("category" to "ORDER", "action" to "new_order", "order_id" to "7", "status" to "PENDING")
        )
        assertEquals(OrderPush(orderId = 7, action = OrderPush.NEW_ORDER, status = "PENDING"), newOrder)

        val decided = PushPayload.parse(
            mapOf("category" to "ORDER", "action" to "order_status", "order_id" to "7", "status" to "ACCEPTED")
        )
        assertEquals(OrderPush(orderId = 7, action = OrderPush.ORDER_STATUS, status = "ACCEPTED"), decided)

        // Only the sender is needed to open the chat; the rest is optional.
        assertEquals(
            ChatPush(senderId = 5, senderName = null, conversationId = null, messageId = null),
            PushPayload.parse(mapOf("category" to "CHAT", "action" to "new_message", "sender_id" to "5"))
        )
    }

    @Test
    fun badIdsGiveNull() {
        assertNull(PushPayload.parse(mapOf("category" to "CHAT", "action" to "new_message")))
        assertNull(PushPayload.parse(mapOf("category" to "CHAT", "sender_id" to "abc")))
        assertNull(PushPayload.parse(mapOf("category" to "CHAT", "sender_id" to "0")))
        assertNull(PushPayload.parse(mapOf("category" to "CHAT", "sender_id" to "-3")))
        assertNull(PushPayload.parse(mapOf("category" to "CHAT", "sender_id" to null)))
        assertNull(PushPayload.parse(mapOf("category" to "ORDER", "action" to "new_order")))
        assertNull(PushPayload.parse(mapOf("category" to "ORDER", "action" to "new_order", "order_id" to "x")))
        assertNull(PushPayload.parse(mapOf("category" to "ORDER", "action" to "refund", "order_id" to "7")))
        // No category: a normal launch, or a payload this app does not know.
        assertNull(PushPayload.parse(mapOf("sender_id" to "5")))
        assertNull(PushPayload.parse(mapOf("category" to "PROMO", "sender_id" to "5")))
        assertNull(PushPayload.parse(emptyMap()))
    }

    @Test
    fun aBadOptionalIdIsDroppedNotFatal() {
        assertEquals(
            ChatPush(senderId = 5, senderName = null, conversationId = null, messageId = null),
            PushPayload.parse(
                mapOf("category" to "CHAT", "sender_id" to "5", "conversation_id" to "x", "message_id" to "", "sender_name" to " ")
            )
        )
    }
}
