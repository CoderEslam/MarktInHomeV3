package com.doubleclick.domain.notification

/*
 * Typed push events. The backend sends two kinds (ChatPushListener, OrderPushListener); the native
 * layer (FirebaseMessagingService on Android) hands the push's data map to [PushPayload], asks
 * [PushPolicy] whether to show it, and presents it with its own APIs.
 */
sealed interface PushEvent

/** A new chat message from [senderId] (data `category=CHAT`, `action=new_message`; channel `chat`). */
data class ChatPush(
    val senderId: Long,
    val senderName: String?,
    val conversationId: Long?,
    val messageId: Long?
) : PushEvent

/**
 * An order event (data `category=ORDER`; channel `orders`): [NEW_ORDER] goes to the seller,
 * [ORDER_STATUS] (accepted / cancelled) to the buyer. [status] is the backend's enum name.
 */
data class OrderPush(
    val orderId: Long,
    val action: String,
    val status: String?
) : PushEvent {
    companion object {
        const val NEW_ORDER = "new_order"
        const val ORDER_STATUS = "order_status"
    }
}
