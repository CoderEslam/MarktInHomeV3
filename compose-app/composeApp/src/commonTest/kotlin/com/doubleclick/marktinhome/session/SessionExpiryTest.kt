package com.doubleclick.marktinhome.session

import com.doubleclick.data.SessionExpiry
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When a 401 must sign the user out (a revoked token must not leave the app "signed in"). */
class SessionExpiryTest {

    private val base = "http://10.0.2.2:8080/api/v1"
    private val token = "t"

    @Test
    fun sessionExpiryIgnoresLoginPath() {
        assertFalse(SessionExpiry.isExpired(401, "$base/auth/login", "Bearer $token", token))
    }

    @Test
    fun sessionExpiryIgnoresEveryAuthPath() {
        SessionExpiry.AUTH_PATHS.forEach {
            assertFalse(SessionExpiry.isExpired(401, "$base/$it", "Bearer $token", token), it)
        }
    }

    @Test
    fun aDeadTokenOnLogoutDoesNotShowTheSessionExpiredNotice() {
        assertFalse(SessionExpiry.isExpired(401, "$base/auth/logout", "Bearer $token", token))
    }

    @Test
    fun sessionExpiryOnRevokedToken() {
        assertTrue(SessionExpiry.isExpired(401, "$base/me", "Bearer $token", token))
        assertFalse(SessionExpiry.isExpired(401, "$base/me", "Bearer $token", "other"))
        assertFalse(SessionExpiry.isExpired(403, "$base/me", "Bearer $token", token))
    }

    @Test
    fun aRequestWithoutATokenDoesNotSignAnyoneOut() {
        assertFalse(SessionExpiry.isExpired(401, "$base/me", "Bearer ", ""))
        assertFalse(SessionExpiry.isExpired(401, "$base/me", null, token))
    }
}
