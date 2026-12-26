package com.doubleclick.marktinhome.core.push

import com.doubleclick.data.PushRegistration
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.core.link.LinkNavigation
import com.doubleclick.marktinhome.pushPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import kotlin.coroutines.cancellation.CancellationException

/**
 * Keeps the backend's copy of this device's push token current (`POST me/devices`), so pushes
 * reach this device while the app is closed. Sent after a token refresh (when signed in) and after
 * sign-in. Best effort: a failed send is retried with the next token refresh or sign-in.
 */
object PushSync : KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Removes every notification on screen; the platform installs it (Android: BaseApp). */
    var clearNotifications: () -> Unit = {}

    fun onNewToken(token: String) {
        if (token.isBlank()) return
        PushRegistration.deviceToken = token
        registerCurrentToken()
    }

    /** Sign-in: the token Firebase gave before anyone was signed in now belongs to this account. */
    fun registerCurrentToken() {
        val token = PushRegistration.deviceToken ?: return
        scope.launch {
            try {
                register(get(), get(), token)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline, or Koin not started yet: the next token refresh or sign-in sends it.
            }
        }
    }

    /** Sends [token] when someone is signed in; false when nobody is (nothing to register it to). */
    internal suspend fun register(settingsManager: SettingsManager, userUseCase: UserUseCase, token: String): Boolean {
        if (settingsManager.getToken().isEmpty()) return false
        userUseCase.registerDevice(DeviceRequest(token = token, platform = pushPlatform())) {}
        return true
    }

    /** Sign-out: the next account must not open this one's chat, nor see its notifications. */
    fun onSignedOut() {
        PushNavigation.pending.value = null
        LinkNavigation.pending.value = null
        clearNotifications()
    }
}
