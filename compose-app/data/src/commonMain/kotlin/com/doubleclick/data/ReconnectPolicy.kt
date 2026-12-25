package com.doubleclick.data

import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.websocket.WebSocketException
import io.ktor.http.HttpStatusCode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** When the live socket tries again after it dropped or could not connect. */
object ReconnectPolicy {

    private val backoff = listOf(1, 2, 4, 8, 16).map { it.seconds }
    private val maxDelay = 30.seconds

    /**
     * Ktor's WebSockets plugin turns a refused handshake (OkHttp hands the HTTP answer on as the call's response)
     * into `WebSocketException("Handshake exception, expected status code 101 but was <status>")`: the status is
     * only in the message.
     */
    private val refusedHandshake = Regex("""^Handshake exception, expected status code \d+ but was (\d{3})$""")

    /** 1, 2, 4, 8, 16 s, then 30 s for every later [attempt] (0 is the first retry). */
    fun delayFor(attempt: Int): Duration = backoff.getOrElse(attempt) { maxDelay }

    /** False when the server refused the token (401): retrying cannot help, the session is over. */
    fun shouldRetry(failure: Throwable): Boolean = handshakeStatus(failure) != HttpStatusCode.Unauthorized.value

    /** The HTTP status the server answered a refused handshake with; null when [failure] is not one. */
    fun handshakeStatus(failure: Throwable): Int? = when (failure) {
        is WebSocketException -> refusedHandshake.find(failure.message.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        is ResponseException -> failure.response.status.value
        else -> null
    }
}
