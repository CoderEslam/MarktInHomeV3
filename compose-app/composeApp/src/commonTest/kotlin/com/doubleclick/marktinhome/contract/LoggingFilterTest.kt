package com.doubleclick.marktinhome.contract

import com.doubleclick.data.isLoggable
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoggingFilterTest {
    @Test
    fun authRequestsAreNeverLogged() {
        listOf("login", "register", "logout", "forgot-password", "reset-password").forEach {
            assertFalse(isLoggable("http://10.0.2.2:8080/api/v1/auth/$it"), it)
        }
    }

    @Test
    fun theDevicePushTokenIsNeverLogged() {
        // `POST me/devices` carries this device's FCM token in its body.
        assertFalse(isLoggable("http://10.0.2.2:8080/api/v1/me/devices"))
        assertTrue(isLoggable("http://10.0.2.2:8080/api/v1/me"))
    }

    @Test
    fun otherRequestsAreLogged() {
        assertTrue(isLoggable("http://10.0.2.2:8080/api/v1/products?page=1"))
    }
}
