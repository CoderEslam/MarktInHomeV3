package com.doubleclick.marktinhome.session

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.user.User
import com.doubleclick.marktinhome.core.session.SessionDestination
import com.doubleclick.marktinhome.core.session.sessionDestination
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class SessionDestinationTest {

    private val settings = SettingsManager(MapSettings())

    @Test
    fun onboardingComesFirst() {
        assertEquals(SessionDestination.Onboarding, sessionDestination(settings))
        settings.saveSession("tok", User(id = 1))
        assertEquals(SessionDestination.Onboarding, sessionDestination(settings))
    }

    @Test
    fun afterOnboardingATokenGoesToMainOtherwiseLogin() {
        settings.setOnboardingDone()
        assertEquals(SessionDestination.Login, sessionDestination(settings))
        settings.saveSession("tok", User(id = 1))
        assertEquals(SessionDestination.Main, sessionDestination(settings))
    }
}
