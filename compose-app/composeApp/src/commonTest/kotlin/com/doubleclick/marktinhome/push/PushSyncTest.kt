package com.doubleclick.marktinhome.push

import com.doubleclick.data.PushRegistration
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.profile.FakeUserRepo
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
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
        stopKoin()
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
    fun withoutATokenThereIsNothingToRegister() = runTest {
        // Signed in and Koin up: only the missing token can stop the send.
        val signedIn = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) }
        startKoin { modules(module { single { signedIn }; single { UserUseCase(repo) } }) }
        assertNull(PushRegistration.deviceToken)

        // Firebase is not configured: sign-in calls this and nothing is sent.
        PushSync.registerCurrentToken()
        assertNull(PushRegistration.deviceToken)

        // The same wiring does send once a token exists, so the list below would have caught a send.
        PushSync.onNewToken("fcm-3")
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { while (repo.devices.isEmpty()) delay(10) }
        }
        assertEquals(listOf(DeviceRequest(token = "fcm-3", platform = "android")), repo.devices)
    }
}
