package com.doubleclick.data

import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.Message
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * The live socket's text frames, as the backend writes and reads them. Server → app: `message`, `deleted`,
 * `read`, `typing`, `presence`. App → server: only `typing` and `read`.
 */
object ChatFrames {

    @Serializable
    private data class MessageFrame(val message: Message)

    @Serializable
    private data class DeletedFrame(val conversationId: Long, val messageId: Long)

    @Serializable
    private data class ReadFrame(val conversationId: Long, val userId: Long, val lastMessageId: Long)

    @Serializable
    private data class TypingFrame(val fromUserId: Long)

    @Serializable
    private data class PresenceFrame(val userId: Long, val online: Boolean, val lastSeenAt: String? = null)

    private val json = json()

    /** The event a server frame carries; null for an unknown type or a broken frame. Never throws. */
    fun parseFrame(text: String): ChatSocketEvent? = try {
        val frame = json.parseToJsonElement(text).jsonObject
        when ((frame["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content) {
            "message" -> ChatSocketEvent.MessageReceived(frame.decode<MessageFrame>().message)
            "deleted" -> frame.decode<DeletedFrame>().let { ChatSocketEvent.MessageDeleted(it.conversationId, it.messageId) }
            "read" -> frame.decode<ReadFrame>().let { ChatSocketEvent.Read(it.conversationId, it.userId, it.lastMessageId) }
            "typing" -> ChatSocketEvent.Typing(frame.decode<TypingFrame>().fromUserId)
            "presence" -> frame.decode<PresenceFrame>().let { ChatSocketEvent.Presence(it.userId, it.online, it.lastSeenAt) }
            else -> null
        }
    } catch (_: Exception) {
        // Not JSON, not an object, or a field missing: the frame is dropped (never logged, it may hold a message).
        null
    }

    /** "I am typing to [toUserId]"; the server forwards at most one per 2 s. */
    fun typingFrame(toUserId: Long): String = buildJsonObject {
        put("type", "typing")
        put("toUserId", toUserId)
    }.toString()

    /** Same effect as `POST conversations/{userId}/read`. */
    fun readFrame(userId: Long, lastMessageId: Long): String = buildJsonObject {
        put("type", "read")
        put("userId", userId)
        put("lastMessageId", lastMessageId)
    }.toString()

    private inline fun <reified T> JsonObject.decode(): T = json.decodeFromJsonElement(this)
}
