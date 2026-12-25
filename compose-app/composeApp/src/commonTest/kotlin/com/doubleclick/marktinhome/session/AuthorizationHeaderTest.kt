package com.doubleclick.marktinhome.session

import com.doubleclick.data.SessionRevoker
import com.doubleclick.data.SettingsManager
import com.doubleclick.data.createHttpClient
import com.doubleclick.domain.model.user.User
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.request.get
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the server really receives, with the real client (only the engine is a mock). */
class AuthorizationHeaderTest {

    @Test
    fun logoutRevokeSendsExactlyOneAuthorizationValueEvenThoughTheSessionIsClearedRightAfter() = runTest {
        // The revoke runs on another thread while the session is cleared here: repeat so a race that
        // appends the (by then empty) saved token cannot slip through by luck.
        repeat(30) {
            val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }
            val seen = CompletableDeferred<HttpRequestData>()
            val client = createHttpClient(settings, MockEngine { request -> seen.complete(request); respondOk() })

            SessionRevoker(client).revoke("tok")
            settings.clearSession()

            val request = withContext(Dispatchers.Default) { withTimeout(5_000) { seen.await() } }
            assertEquals(listOf("Bearer tok"), request.headers.getAll(HttpHeaders.Authorization))
        }
    }

    @Test
    fun aSignedOutRequestSendsNoAuthorizationHeader() = runTest {
        val seen = CompletableDeferred<HttpRequestData>()
        val client = createHttpClient(
            SettingsManager(MapSettings()),
            MockEngine { request -> seen.complete(request); respondOk() }
        )

        client.get("products")

        assertTrue(seen.await().headers.getAll(HttpHeaders.Authorization).isNullOrEmpty())
    }

    @Test
    fun aSignedInRequestSendsTheSavedToken() = runTest {
        val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }
        val seen = CompletableDeferred<HttpRequestData>()
        val client = createHttpClient(settings, MockEngine { request -> seen.complete(request); respondOk() })

        client.get("products")

        assertEquals(listOf("Bearer tok"), seen.await().headers.getAll(HttpHeaders.Authorization))
    }
}
