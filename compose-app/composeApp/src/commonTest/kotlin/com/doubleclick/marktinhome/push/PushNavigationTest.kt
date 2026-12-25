package com.doubleclick.marktinhome.push

import com.doubleclick.domain.notification.ChatPush
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.marktinhome.core.push.NotificationDestination
import com.doubleclick.marktinhome.core.push.PushNavigation
import com.doubleclick.marktinhome.core.push.PushSync
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PushNavigationTest {

    @AfterTest
    fun tearDown() {
        PushNavigation.pending.value = null
    }

    @Test
    fun tapDestinationFromPushData() {
        assertEquals(
            NotificationDestination.Chat(5),
            PushNavigation.destinationFor(ChatPush(senderId = 5, senderName = null, conversationId = 1, messageId = 2))
        )
        assertEquals(
            NotificationDestination.IncomingOrders,
            PushNavigation.destinationFor(OrderPush(orderId = 7, action = OrderPush.NEW_ORDER, status = "PENDING"))
        )
        assertEquals(
            NotificationDestination.MyOrders,
            PushNavigation.destinationFor(OrderPush(orderId = 7, action = OrderPush.ORDER_STATUS, status = "ACCEPTED"))
        )
    }

    @Test
    fun aTappedPushBecomesThePendingDestination() {
        PushNavigation.onTapped(mapOf("category" to "CHAT", "action" to "new_message", "sender_id" to "5"))
        assertEquals(NotificationDestination.Chat(5), PushNavigation.pending.value)

        PushNavigation.onTapped(mapOf("category" to "ORDER", "action" to "order_status", "order_id" to "7"))
        assertEquals(NotificationDestination.MyOrders, PushNavigation.pending.value)
    }

    @Test
    fun aNormalLaunchLeavesThePendingDestinationAlone() {
        PushNavigation.onTapped(mapOf("category" to "CHAT", "sender_id" to "5"))
        // A launcher start has no push data at all.
        PushNavigation.onTapped(emptyMap())
        assertEquals(NotificationDestination.Chat(5), PushNavigation.pending.value)
    }

    @Test
    fun signingOutDropsThePendingDestination() {
        // Otherwise the next account to sign in would open the previous account's chat.
        PushNavigation.onTapped(mapOf("category" to "CHAT", "sender_id" to "5"))
        PushSync.onSignedOut()
        assertNull(PushNavigation.pending.value)
    }
}
