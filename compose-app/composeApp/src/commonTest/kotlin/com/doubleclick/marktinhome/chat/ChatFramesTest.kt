package com.doubleclick.marktinhome.chat

import com.doubleclick.data.ChatFrames
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.model.chat.MessageType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** The live frames, exactly as the backend's ChatFrameListener / ChatSocketHandler / PresenceService write them. */
class ChatFramesTest {

    private val messageFrame = """
        {"type":"message","message":{"id":41,"conversationId":5,"senderId":7,"type":"TEXT","body":"hi",
        "mediaUrl":null,"replyTo":{"id":40,"senderId":9,"type":"IMAGE","preview":"Photo","deleted":false},
        "deleted":false,"createdAt":"2026-12-25T10:00:00.000Z","clientId":"c-1"}}
    """.trimIndent()

    @Test
    fun parsesEveryServerFrame() {
        val received = assertIs<ChatSocketEvent.MessageReceived>(ChatFrames.parseFrame(messageFrame))
        with(received.message) {
            assertEquals(41L, id)
            assertEquals(5L, conversationId)
            assertEquals(7L, senderId)
            assertEquals(MessageType.TEXT, type)
            assertEquals("hi", body)
            assertNull(mediaUrl)
            assertEquals(40L, replyTo?.id)
            assertEquals(MessageType.IMAGE, replyTo?.type)
            assertEquals("Photo", replyTo?.preview)
            assertEquals("2026-12-25T10:00:00.000Z", createdAt)
            assertEquals("c-1", clientId)
        }

        assertEquals(
            ChatSocketEvent.MessageDeleted(conversationId = 5, messageId = 41),
            ChatFrames.parseFrame("""{"type":"deleted","conversationId":5,"messageId":41}""")
        )
        assertEquals(
            ChatSocketEvent.Read(conversationId = 5, userId = 9, lastMessageId = 41),
            ChatFrames.parseFrame("""{"type":"read","conversationId":5,"userId":9,"lastMessageId":41}""")
        )
        assertEquals(
            ChatSocketEvent.Typing(fromUserId = 9),
            ChatFrames.parseFrame("""{"type":"typing","fromUserId":9}""")
        )
        assertEquals(
            ChatSocketEvent.Presence(userId = 9, online = true, lastSeenAt = null),
            ChatFrames.parseFrame("""{"type":"presence","userId":9,"online":true,"lastSeenAt":null}""")
        )
        assertEquals(
            ChatSocketEvent.Presence(userId = 9, online = false, lastSeenAt = "2026-12-25T10:05:00.000Z"),
            ChatFrames.parseFrame("""{"type":"presence","userId":9,"online":false,"lastSeenAt":"2026-12-25T10:05:00.000Z"}""")
        )

        assertNull(ChatFrames.parseFrame("""{"type":"weird"}"""))
        assertNull(ChatFrames.parseFrame("not json"))
    }

    @Test
    fun aBrokenOrIncompleteFrameIsDroppedNotThrown() {
        assertNull(ChatFrames.parseFrame(""))
        assertNull(ChatFrames.parseFrame("[1,2]"))
        assertNull(ChatFrames.parseFrame("""{"type":"read","conversationId":5}"""))
        assertNull(ChatFrames.parseFrame("""{"type":"message","message":"oops"}"""))
        assertNull(ChatFrames.parseFrame("""{"type":7}"""))
    }

    @Test
    fun aMessageTypeThisAppDoesNotKnowIsUnknown() {
        val frame = messageFrame.replace("\"type\":\"TEXT\"", "\"type\":\"STICKER\"")
        val received = assertIs<ChatSocketEvent.MessageReceived>(ChatFrames.parseFrame(frame))
        assertEquals(MessageType.UNKNOWN, received.message.type)
    }

    @Test
    fun typingFrameShape() {
        assertEquals(
            JsonObject(mapOf("type" to JsonPrimitive("typing"), "toUserId" to JsonPrimitive(7))),
            Json.parseToJsonElement(ChatFrames.typingFrame(7))
        )
    }

    @Test
    fun readFrameShape() {
        assertEquals(
            JsonObject(mapOf("type" to JsonPrimitive("read"), "userId" to JsonPrimitive(9), "lastMessageId" to JsonPrimitive(41))),
            Json.parseToJsonElement(ChatFrames.readFrame(userId = 9, lastMessageId = 41))
        )
    }
}
