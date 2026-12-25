package com.doubleclick.data

import com.doubleclick.domain.model.chat.ChatSocketEvent
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * The live chat socket (`/ws`): one connection at a time, kept open while the app is in the foreground
 * ([start] / [stop], see ChatSocketLifecycle).
 *
 * - It never connects without a saved token, and gives up when the token is gone.
 * - A dropped or failed connection is retried with [ReconnectPolicy]'s backoff; the count starts again only
 *   after a connection that worked (a frame arrived, or it stayed up [STABLE_AFTER]): a server that accepts and
 *   closes at once is not hammered every second.
 * - A refused token (401 on the handshake) ends the session through [SessionExpiry], like a 401 on any call,
 *   and the socket stops.
 * - Frames sent while it is down are dropped: the screens keep using REST, and reload on [ChatSocketEvent.Connected].
 */
class ChatSocket(
    private val settingsManager: SettingsManager,
    private val client: HttpClient = clientWebSocket(settingsManager),
    // The pause before the next attempt; a test records it instead of waiting.
    private val wait: suspend (Duration) -> Unit = { delay(it) }
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _events = MutableSharedFlow<ChatSocketEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<ChatSocketEvent> = _events.asSharedFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val lock = SynchronizedObject()
    private var connection: Job? = null

    @Volatile
    private var session: DefaultClientWebSocketSession? = null

    /** Connects, unless a connection is already running. */
    fun start() {
        synchronized(lock) {
            if (connection?.isActive == true) return
            val previous = connection
            connection = scope.launch {
                // A stop() right before this start(): the old connection is fully closed before a new one opens.
                previous?.cancelAndJoin()
                connectLoop()
            }
        }
    }

    /** Closes the connection and stops retrying. */
    fun stop() {
        synchronized(lock) { connection?.cancel() }
    }

    fun sendTyping(toUserId: Long) = send(ChatFrames.typingFrame(toUserId))

    fun sendRead(userId: Long, lastMessageId: Long) = send(ChatFrames.readFrame(userId, lastMessageId))

    private fun send(text: String) {
        session?.outgoing?.trySend(Frame.Text(text))
    }

    private suspend fun connectLoop() {
        var attempt = 0
        while (true) {
            val token = settingsManager.getToken()
            if (token.isEmpty()) return
            var openedAt: TimeMark? = null
            var gotFrame = false
            try {
                client.webSocket(Constants.SOCKET_URL) {
                    openedAt = TimeSource.Monotonic.markNow()
                    session = this
                    _connected.value = true
                    if (Constants.DEBUGMODE) println("ChatSocket: connected")
                    _events.emit(ChatSocketEvent.Connected)
                    for (frame in incoming) {
                        gotFrame = true
                        if (frame is Frame.Text) ChatFrames.parseFrame(frame.readText())?.let { _events.emit(it) }
                    }
                }
            } catch (_: CancellationException) {
                // stop() cancelled this loop: it ends here. Anything else (the connection itself was
                // cancelled, e.g. a session Ktor closed) is retried like any other drop.
                currentCoroutineContext().ensureActive()
                if (Constants.DEBUGMODE) println("ChatSocket: connection cancelled")
            } catch (e: Exception) {
                if (!ReconnectPolicy.shouldRetry(e)) {
                    // Only when the refused token is still the saved one: a late answer for a previous
                    // session must not sign out the account that is signed in now.
                    if (token == settingsManager.getToken()) SessionExpiry.notifyExpired()
                    return
                }
                // Only the class: the message may echo the request.
                if (Constants.DEBUGMODE) println("ChatSocket: connection failed (${e::class.simpleName})")
            } finally {
                session = null
                if (_connected.value) {
                    _connected.value = false
                    _events.tryEmit(ChatSocketEvent.Disconnected)
                }
            }
            // Only a connection that worked starts the count again.
            if (gotFrame || openedAt?.let { it.elapsedNow() >= STABLE_AFTER } == true) attempt = 0
            val pause = ReconnectPolicy.delayFor(attempt++)
            if (Constants.DEBUGMODE) println("ChatSocket: reconnecting in $pause (attempt $attempt)")
            wait(pause)
        }
    }

    private companion object {
        /** A connection up this long counts as working even when no frame came. */
        val STABLE_AFTER = 30.seconds
    }
}
