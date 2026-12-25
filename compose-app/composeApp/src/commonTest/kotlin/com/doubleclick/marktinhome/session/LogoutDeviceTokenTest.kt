package com.doubleclick.marktinhome.session

import com.doubleclick.data.PushRegistration
import com.doubleclick.data.SessionRevoker
import com.doubleclick.data.SettingsManager
import com.doubleclick.data.createHttpClient
import com.doubleclick.domain.model.user.User
import com.russhwolf.settings.MapSettings
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** `POST auth/logout` names this device's push token, so the server stops pushing to it. */
class LogoutDeviceTokenTest {

    @AfterTest
    fun tearDown() {
        PushRegistration.deviceToken = null
    }

    /** The `deviceToken` the server receives (JsonNull when none). */
    private suspend fun sentDeviceToken(): JsonElement? {
        val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }
        val seen = CompletableDeferred<String>()
        val client = createHttpClient(settings, MockEngine { request ->
            seen.complete((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
            respondOk()
        })
        SessionRevoker(client).revoke("tok")
        val body = withContext(Dispatchers.Default) { withTimeout(5_000) { seen.await() } }
        return Json.parseToJsonElement(body).jsonObject["deviceToken"]
    }

    @Test
    fun logoutSendsTheDevicePushToken() = runTest {
        PushRegistration.deviceToken = "fcm-1"
        assertEquals(JsonPrimitive("fcm-1"), sentDeviceToken())
    }

    @Test
    fun withoutPushTheTokenIsNull() = runTest {
        // No google-services.json: Firebase never gives a token.
        assertEquals(JsonNull, sentDeviceToken())
    }
}
