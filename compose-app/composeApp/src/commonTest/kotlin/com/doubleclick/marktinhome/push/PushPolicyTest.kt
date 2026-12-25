package com.doubleclick.marktinhome.push

import com.doubleclick.domain.notification.ChatPush
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.domain.notification.PushPolicy
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PushPolicyTest {

    private val chatFrom5 = ChatPush(senderId = 5, senderName = "Ana", conversationId = 1, messageId = 2)
    private val order = OrderPush(orderId = 7, action = OrderPush.NEW_ORDER, status = "PENDING")

    @Test
    fun notificationSuppressedForOpenChat() {
        // The chat with the sender is on screen: the message is already visible there.
        assertFalse(PushPolicy.shouldShow(chatFrom5, openPeerId = 5, signedIn = true))
        assertTrue(PushPolicy.shouldShow(chatFrom5, openPeerId = 6, signedIn = true))
        assertTrue(PushPolicy.shouldShow(chatFrom5, openPeerId = null, signedIn = true))
        // An order is never hidden by an open chat.
        assertTrue(PushPolicy.shouldShow(order, openPeerId = 5, signedIn = true))
        assertTrue(PushPolicy.shouldShow(order, openPeerId = null, signedIn = true))
    }

    @Test
    fun nothingIsShownWhenSignedOut() {
        // A push for the previous account must not appear after logout.
        assertFalse(PushPolicy.shouldShow(chatFrom5, null, signedIn = false))
        assertFalse(PushPolicy.shouldShow(order, null, signedIn = false))
        assertFalse(PushPolicy.shouldShow(chatFrom5, openPeerId = 6, signedIn = false))
    }
}
