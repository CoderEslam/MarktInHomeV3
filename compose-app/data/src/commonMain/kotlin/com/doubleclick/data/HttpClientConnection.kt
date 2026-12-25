package com.doubleclick.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.pingInterval
import io.ktor.client.request.header
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.KotlinxWebsocketSerializationConverter
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

/**
 * Whether Ktor Logging may log a call. auth requests carry passwords and their answers carry
 * the access token, and `me/devices` carries this device's push token, so they are never logged
 * (not even headers).
 */
fun isLoggable(url: String): Boolean = !url.contains("/auth/") && !url.contains("/me/devices")

/** [engine] is for tests (a MockEngine); the app uses the platform default. */
fun createHttpClient(settingsManager: SettingsManager, engine: HttpClientEngine? = null): HttpClient {
    val configure: HttpClientConfig<*>.() -> Unit = {
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 30_000
            socketTimeoutMillis = 60_000
        }
        if (Constants.DEBUGMODE) {
            install(Logging) {
                level = LogLevel.ALL // Choose the level of detail (BODY, HEADERS, INFO, ALL)
                logger = Logger.SIMPLE // You can also use Logger.DEFAULT or a custom logger
                sanitizeHeader { it == HttpHeaders.Authorization } // tokens never reach logcat
                filter { isLoggable(it.url.buildString()) } // no passwords / tokens of auth calls
            }
        }
        install(ContentNegotiation) {
            json(Json {
                prettyPrint = true
                isLenient = true
                ignoreUnknownKeys = true
                encodeDefaults = true
                coerceInputValues = true
            })
        }
        install(DefaultRequest) {
            // Services call relative paths such as "products".
            url(Constants.BASE_URL)
            // Only when signed in, and never on top of a header the call set itself (logout passes the
            // token it is revoking: appending a second, empty one made the server see "Bearer tok,Bearer ").
            val token = settingsManager.getString(Constants.TOKEN_KEY, "")
            if (token.isNotEmpty() && !headers.contains(HttpHeaders.Authorization)) header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
        }
        installSessionExpiry(settingsManager)
    }
    return if (engine == null) HttpClient(configure) else HttpClient(engine, configure)
}

// Multipart / file upload client: no default JSON content type (the multipart body brings its own).
// ContentNegotiation stays so the upload's JSON answer decodes like any other response.
fun createHttpClientSendFile(settingsManager: SettingsManager): HttpClient {
    return HttpClient {
        install(HttpTimeout) {
            // Only uploads use this client: a 50 MB video on a slow line takes minutes. A stalled one
            // still fails after the socket timeout.
            requestTimeoutMillis = 600_000
            connectTimeoutMillis = 60_000
            socketTimeoutMillis = 60_000
        }
        if (Constants.DEBUGMODE) {
            install(Logging) {
                level = LogLevel.INFO // not ALL: the body is the file
                logger = Logger.SIMPLE
                sanitizeHeader { it == HttpHeaders.Authorization }
                filter { isLoggable(it.url.buildString()) }
            }
        }
        install(ContentNegotiation) {
            json(com.doubleclick.data.json())
        }
        install(DefaultRequest) {
            url(Constants.BASE_URL)
            // Only when signed in, and never on top of a header the call set itself (logout passes the
            // token it is revoking: appending a second, empty one made the server see "Bearer tok,Bearer ").
            val token = settingsManager.getString(Constants.TOKEN_KEY, "")
            if (token.isNotEmpty() && !headers.contains(HttpHeaders.Authorization)) header(HttpHeaders.Authorization, "Bearer $token")
        }
        installSessionExpiry(settingsManager)
    }
}

// A 401 on an authenticated call means the saved token is dead: tell the app so it can
// sign out and go back to the start screen (the call itself still fails as usual).
private fun HttpClientConfig<*>.installSessionExpiry(settingsManager: SettingsManager) {
    HttpResponseValidator {
        validateResponse { response ->
            val request = response.call.request
            if (SessionExpiry.isExpired(
                    status = response.status.value,
                    url = request.url.toString(),
                    sentAuthorization = request.headers[HttpHeaders.Authorization],
                    currentToken = settingsManager.getString(Constants.TOKEN_KEY, "")
                )
            ) {
                SessionExpiry.notifyExpired()
            }
        }
    }
}

fun json(): Json {
    return Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }
}

/**
 * The live chat socket's client (see ChatSocket). The token goes in the handshake as
 * `Sec-WebSocket-Protocol: bearer,<token>`, read again on every connect. A ping every 20 s keeps the
 * connection (and the user's presence) alive and finds a dead one.
 */
fun clientWebSocket(settingsManager: SettingsManager): HttpClient {
    return HttpClient() {
        if (Constants.DEBUGMODE) {
            install(Logging) {
                level = LogLevel.ALL // Choose the level of detail (BODY, HEADERS, INFO, ALL)
                logger = Logger.SIMPLE // You can also use Logger.DEFAULT or a custom logger
                sanitizeHeader { it == HttpHeaders.SecWebSocketProtocol } // it carries the token
            }
        }
        install(WebSockets) {
            contentConverter = KotlinxWebsocketSerializationConverter(Json)
            pingInterval = 20.seconds
        }
        install(DefaultRequest) {
            val token = settingsManager.getString(Constants.TOKEN_KEY, "")
            if (token.isNotEmpty()) {
                header(HttpHeaders.SecWebSocketProtocol, "bearer,$token")
            }
            contentType(ContentType.Application.Json)
        }
        install(ContentNegotiation) {
            json(com.doubleclick.data.json())
        }
    }
}
