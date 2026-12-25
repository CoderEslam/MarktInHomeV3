package com.doubleclick.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Signals that the server rejected the saved session (HTTP 401 on an authenticated call): the
 * token was revoked or expired. The app root listens and clears the session, then restarts at the
 * start screen, instead of leaving the user "signed in" on screens that can no longer load anything.
 */
object SessionExpiry {

    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    /** Endpoints whose 401 does not mean "session expired": wrong credentials, or logging out of an already dead session. */
    val AUTH_PATHS = listOf("auth/login", "auth/register", "auth/forgot-password", "auth/reset-password", "auth/logout")

    /**
     * True when a response means the *current* session is no longer valid:
     * - status 401,
     * - not an authentication endpoint (a wrong password also answers 401),
     * - the request carried a token, and it is still the saved one. A late 401 from a request sent
     *   with a previous session's token must not sign out the account that is signed in now.
     */
    fun isExpired(status: Int, url: String, sentAuthorization: String?, currentToken: String): Boolean {
        if (status != 401) return false
        val path = url.substringBefore('?').trimEnd('/').substringAfterLast("/api/v1/")
        if (path in AUTH_PATHS) return false
        val sentToken = sentAuthorization?.removePrefix("Bearer")?.trim().orEmpty()
        return sentToken.isNotEmpty() && sentToken == currentToken
    }

    internal fun notifyExpired() {
        _events.tryEmit(Unit)
    }
}
