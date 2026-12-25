package com.doubleclick.marktinhome.session

import com.doubleclick.data.SettingsManager
import com.doubleclick.data.TokenRevoker
import com.doubleclick.domain.model.user.User
import com.doubleclick.marktinhome.core.session.performLogout
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LogoutTest {

    private val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }

    @Test
    fun logoutClearsTheSessionAndRestartsEvenIfTheServerNeverAnswers() {
        val revoked = mutableListOf<String>()
        var restarts = 0
        // The revoker only records the token: like a server that never answers, it never reports back.
        performLogout(settings, TokenRevoker { revoked += it }) { restarts++ }

        assertEquals(listOf("tok"), revoked)
        assertEquals("", settings.getToken())
        assertEquals(User(), settings.getUser())
        assertEquals(1, restarts)
    }

    @Test
    fun theRevokerGetsTheTokenBeforeTheSessionIsCleared() {
        var tokenSeenWhileSessionWasStillSaved = false
        performLogout(settings, TokenRevoker { tokenSeenWhileSessionWasStillSaved = it == "tok" && settings.getToken() == "tok" }) {}

        assertTrue(tokenSeenWhileSessionWasStillSaved)
    }

    @Test
    fun logoutDoesNotDependOnAnyScreenModel() {
        // No screen model is involved at all: nothing can be disposed or cancelled mid-logout.
        var restarted = false
        performLogout(settings, TokenRevoker { }) { restarted = true }
        assertTrue(restarted)
    }
}
