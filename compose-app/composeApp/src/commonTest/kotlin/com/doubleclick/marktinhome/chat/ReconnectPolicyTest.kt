package com.doubleclick.marktinhome.chat

import com.doubleclick.data.ReconnectPolicy
import io.ktor.client.plugins.websocket.WebSocketException
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class ReconnectPolicyTest {

    @Test
    fun backoffCapsAt30s() {
        assertEquals(
            listOf(1, 2, 4, 8, 16, 30, 30, 30).map { it.seconds },
            (0..7).map { ReconnectPolicy.delayFor(it) }
        )
        assertEquals(30.seconds, ReconnectPolicy.delayFor(1_000))
    }

    /**
     * Ktor 3.6.3 + OkHttp: a refused handshake is not an engine failure. OkHttpWebsocketSession.onFailure hands
     * the 401 response on as the call's response, then the WebSockets plugin throws exactly this exception
     * (WebSockets.kt: "Handshake exception, expected status code 101 but was <status>").
     */
    @Test
    fun handshake401StopsAndExpiresSession() {
        val refused = WebSocketException("Handshake exception, expected status code 101 but was 401")
        assertEquals(401, ReconnectPolicy.handshakeStatus(refused))
        assertFalse(ReconnectPolicy.shouldRetry(refused))

        assertTrue(ReconnectPolicy.shouldRetry(IOException("Failed to connect to /10.0.2.2:8080")))
    }

    @Test
    fun otherHandshakeFailuresAreRetried() {
        assertTrue(ReconnectPolicy.shouldRetry(WebSocketException("Handshake exception, expected status code 101 but was 502")))
        assertTrue(ReconnectPolicy.shouldRetry(WebSocketException("Handshake exception, expected `WebSocketSession` content but was Foo")))
        // The status is read, not the wording alone: a message that merely mentions 401 is not a refused handshake.
        assertNull(ReconnectPolicy.handshakeStatus(IllegalStateException("but was 401")))
        assertTrue(ReconnectPolicy.shouldRetry(IllegalStateException("but was 401")))
    }
}
