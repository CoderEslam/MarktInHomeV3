package com.doubleclick.data

import com.doubleclick.domain.model.auth.LogoutRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Revokes a session token on the server when the user logs out. */
fun interface TokenRevoker {
    fun revoke(token: String)
}

/**
 * Calls `POST auth/logout` so the token stops working on the server, not only on this device.
 *
 * Fire-and-forget on its own app-lifetime scope: logout must not wait for the network, and the
 * screens that trigger it are disposed right away. The token is passed explicitly because the
 * session is cleared before the request runs. Failures (offline, already revoked) are ignored on
 * purpose: the local session is gone either way.
 */
class SessionRevoker(private val client: HttpClient) : TokenRevoker {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun revoke(token: String) {
        if (token.isBlank()) return
        val pushToken = PushRegistration.deviceToken
        scope.launch {
            try {
                client.post(Constants.LOGOUT) {
                    headers { set(HttpHeaders.Authorization, "Bearer $token") }
                    // This device's push token (null without Firebase): the server stops pushing
                    // the account to this device too.
                    setBody(LogoutRequest(deviceToken = pushToken))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline or already revoked: nothing to do.
            }
        }
    }
}
