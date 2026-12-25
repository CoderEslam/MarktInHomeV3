package com.doubleclick.marktinhome.push

import com.doubleclick.data.PushRegistration
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.profile.FakeUserRepo
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PushSyncTest {

    private val repo = FakeUserRepo()

    @AfterTest
    fun tearDown() {
        PushRegistration.deviceToken = null
    }

    @Test
    fun theTokenIsSentOnlyWhenSignedIn() = runTest {
        val signedOut = SettingsManager(MapSettings())
        assertFalse(PushSync.register(signedOut, UserUseCase(repo), "fcm-1"))
        assertTrue(repo.devices.isEmpty())

        val signedIn = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }
        assertTrue(PushSync.register(signedIn, UserUseCase(repo), "fcm-1"))
        assertEquals(listOf(DeviceRequest(token = "fcm-1", platform = "android")), repo.devices)
    }

    @Test
    fun aNewTokenIsKeptForLogoutEvenWhenSignedOut() {
        // No Koin here: the send is best effort and must never throw at the caller.
        PushSync.onNewToken("fcm-2")
        assertEquals("fcm-2", PushRegistration.deviceToken)

        PushSync.onNewToken("  ")
        assertEquals("fcm-2", PushRegistration.deviceToken)
    }

    @Test
    fun withoutATokenThereIsNothingToRegister() {
        assertNull(PushRegistration.deviceToken)
        // Firebase is not configured: sign-in calls this and nothing happens.
        PushSync.registerCurrentToken()
        assertNull(PushRegistration.deviceToken)
    }
}
