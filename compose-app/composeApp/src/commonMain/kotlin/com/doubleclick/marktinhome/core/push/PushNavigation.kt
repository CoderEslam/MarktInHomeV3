package com.doubleclick.marktinhome.core.push

import com.doubleclick.domain.notification.ChatPush
import com.doubleclick.domain.notification.OrderPush
import com.doubleclick.domain.notification.PushEvent
import com.doubleclick.domain.notification.PushPayload
import kotlinx.coroutines.flow.MutableStateFlow

/** Where tapping a notification leads. The screen always reloads from the API (the push proves nothing). */
sealed interface NotificationDestination {
    /** The chat with [userId], the sender. */
    data class Chat(val userId: Long) : NotificationDestination

    /** The seller's incoming orders (a new order). */
    data object IncomingOrders : NotificationDestination

    /** The buyer's orders (one was accepted or cancelled). */
    data object MyOrders : NotificationDestination
}

/**
 * The notification the user tapped, waiting to be opened. The platform entry point (Android:
 * MainActivity, on a cold start and in onNewIntent) calls [onTapped]; MainScreen opens [pending]
 * once someone is signed in, then clears it. Sign-out clears it too (PushSync.onSignedOut).
 */
object PushNavigation {
    val pending = MutableStateFlow<NotificationDestination?>(null)

    fun destinationFor(event: PushEvent): NotificationDestination = when (event) {
        is ChatPush -> NotificationDestination.Chat(event.senderId)
        is OrderPush ->
            if (event.action == OrderPush.NEW_ORDER) NotificationDestination.IncomingOrders
            else NotificationDestination.MyOrders
    }

    /** A tap's data (the push's data keys). Anything that is not one of our pushes is ignored. */
    fun onTapped(data: Map<String, String?>) {
        val event = PushPayload.parse(data) ?: return
        pending.value = destinationFor(event)
    }
}
