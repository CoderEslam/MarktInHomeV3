package com.doubleclick.marktinhome.chat

import com.doubleclick.data.ChatSocket
import com.doubleclick.data.SessionExpiry
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.user.User
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketExtension
import io.ktor.websocket.WebSocketSession
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The live socket against Ktor's MockEngine, which accepts WebSocket requests: the handler answers a
 * handshake with a fake session (or refuses it). The socket runs on its own threads, so the checks wait
 * in real time; the pauses between attempts are recorded instead of waited.
 */
class ChatSocketTest {

    private val connects = MutableStateFlow(0)
    private val waits = MutableStateFlow<List<Duration>>(emptyList())
    private var socket: ChatSocket? = null

    @AfterTest
    fun tearDown() {
        socket?.stop()
    }

    private fun signedIn() = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 1, name = "Me")) }

    /** A socket whose server answers every handshake with [answer]; the pause after the first [maxWaits] never ends. */
    private fun socket(
        settings: SettingsManager = signedIn(),
        maxWaits: Int = Int.MAX_VALUE,
        answer: suspend MockRequestHandleScope.(attempt: Int) -> HttpResponseData
    ): ChatSocket {
        val client = HttpClient(MockEngine { answer(connects.updateAndGetCount()) }) { install(WebSockets) }
        return ChatSocket(settings, client, wait = { pause ->
            waits.update { it + pause }
            if (waits.value.size > maxWaits) awaitCancellation()
        }).also { socket = it }
    }

    private fun MutableStateFlow<Int>.updateAndGetCount(): Int {
        update { it + 1 }
        return value
    }

    /** Accepts the socket; it sends [frames] and then closes, or stays open with [keepOpen]. */
    private fun MockRequestHandleScope.accept(vararg frames: Frame, keepOpen: Boolean = false): HttpResponseData {
        val base = respond("", HttpStatusCode.SwitchingProtocols)
        return HttpResponseData(base.statusCode, base.requestTime, base.headers, base.version, FakeSession(frames.toList(), keepOpen), base.callContext)
    }

    private suspend fun until(condition: () -> Boolean) = withContext(Dispatchers.Default) {
        withTimeout(5_000) { while (!condition()) delay(10) }
    }

    private suspend fun pause(ms: Long) = withContext(Dispatchers.Default) { delay(ms) }

    @Test
    fun noConnectionWithoutAToken() = runTest {
        val socket = socket(settings = SettingsManager(MapSettings())) { accept(keepOpen = true) }

        socket.start()
        pause(300)

        assertEquals(0, connects.value)
        assertTrue(waits.value.isEmpty())
    }

    @Test
    fun startAndStopAreIdempotent() = runTest {
        val socket = socket { accept(keepOpen = true) }

        socket.start()
        socket.start()
        until { socket.connected.value }
        pause(300)
        assertEquals(1, connects.value)

        socket.stop()
        socket.stop()
        until { !socket.connected.value }

        socket.start()
        until { socket.connected.value }
        assertEquals(2, connects.value)
    }

    @Test
    fun aRefusedTokenExpiresTheSessionOnceAndStops() = runTest {
        val expired = MutableStateFlow(0)
        val listener = backgroundScope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            SessionExpiry.events.collect { expired.update { it + 1 } }
        }
        val socket = socket { respond("", HttpStatusCode.Unauthorized) }

        socket.start()
        until { expired.value == 1 }
        pause(300)

        assertEquals(1, connects.value)
        assertEquals(1, expired.value)
        assertTrue(waits.value.isEmpty())
        listener.cancel()
    }

    @Test
    fun theBackoffKeepsGrowingAgainstAServerThatClosesAtOnce() = runTest {
        val socket = socket(maxWaits = 4) { accept() }

        socket.start()
        until { waits.value.size == 5 }

        // Accepted every time, but never a frame: not a working connection, so the count goes on.
        assertEquals(listOf(1, 2, 4, 8, 16).map { it.seconds }, waits.value)
    }

    @Test
    fun theBackoffStartsAgainAfterAConnectionThatWorked() = runTest {
        val socket = socket(maxWaits = 2) { accept(Frame.Text("{}")) }

        socket.start()
        until { waits.value.size == 3 }

        assertEquals(listOf(1, 1, 1).map { it.seconds }, waits.value)
    }

    @Test
    fun aCancellationFromTheConnectionItselfIsRetried() = runTest {
        val socket = socket(maxWaits = 1) { attempt ->
            if (attempt == 1) throw CancellationException("the connection was cancelled, not the socket")
            accept(keepOpen = true)
        }

        socket.start()
        until { socket.connected.value }

        assertEquals(2, connects.value)
        assertEquals(listOf(1.seconds), waits.value)
    }

    /** The server's side of a socket: [frames] arrive, then it closes unless [keepOpen]. */
    private class FakeSession(frames: List<Frame>, keepOpen: Boolean) : WebSocketSession {
        override val coroutineContext: CoroutineContext = Job()
        override var masking: Boolean = false
        override var maxFrameSize: Long = Long.MAX_VALUE
        override val incoming: ReceiveChannel<Frame> = Channel<Frame>(Channel.UNLIMITED).apply {
            frames.forEach { trySend(it) }
            if (!keepOpen) close()
        }
        override val outgoing: SendChannel<Frame> = Channel(Channel.UNLIMITED)
        override val extensions: List<WebSocketExtension<*>> = emptyList()

        override suspend fun flush() = Unit

        @Deprecated("Use cancel() instead.", ReplaceWith("cancel()"))
        override fun terminate() = Unit
    }
}
