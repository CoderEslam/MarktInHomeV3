package com.doubleclick.domain.notification

/**
 * Turns a push's data map (or a notification tap's extras, which carry the same keys) into a
 * [PushEvent]. Never throws: an unknown category, an unknown order action or a missing / bad id
 * gives null, and the push is ignored.
 */
object PushPayload {

    fun parse(data: Map<String, String?>): PushEvent? =
        when (data["category"]?.trim()?.uppercase()) {
            "CHAT" -> positiveLong(data["sender_id"])?.let { senderId ->
                ChatPush(
                    senderId = senderId,
                    senderName = data["sender_name"]?.trim()?.takeIf { it.isNotEmpty() },
                    conversationId = positiveLong(data["conversation_id"]),
                    messageId = positiveLong(data["message_id"])
                )
            }

            "ORDER" -> {
                val orderId = positiveLong(data["order_id"])
                val action = data["action"]?.trim()?.lowercase()
                    ?.takeIf { it == OrderPush.NEW_ORDER || it == OrderPush.ORDER_STATUS }
                if (orderId == null || action == null) null
                else OrderPush(
                    orderId = orderId,
                    action = action,
                    status = data["status"]?.trim()?.takeIf { it.isNotEmpty() }
                )
            }

            else -> null
        }

    private fun positiveLong(value: String?): Long? = value?.trim()?.toLongOrNull()?.takeIf { it > 0 }
}
