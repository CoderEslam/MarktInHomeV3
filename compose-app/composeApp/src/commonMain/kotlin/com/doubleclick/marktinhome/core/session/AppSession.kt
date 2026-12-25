package com.doubleclick.marktinhome.core.session

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.doubleclick.data.Constants
import com.doubleclick.data.SessionExpiry
import com.doubleclick.data.SessionRevoker
import com.doubleclick.data.TokenRevoker
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.ok
import com.doubleclick.marktinhome.generated.resources.session_expired_message
import com.doubleclick.marktinhome.generated.resources.session_expired_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Throws away the whole navigation tree and starts again from the start screen.
 *
 * Screen models are scoped to navigators, and the root navigator lives as long as the app, so
 * popping back to the start screen would reuse models still holding the previous session.
 * Rebuilding the root navigator disposes every one of them.
 */
val LocalRestartApp = staticCompositionLocalOf<() -> Unit> {
    error("LocalRestartApp is provided by App()")
}

/**
 * Logout: asks the server to revoke the token without waiting for it (it runs on the revoker's own
 * scope, so a slow or offline server, or a screen that is already gone, cannot hold the logout
 * back), clears the saved session, drops the pending notification tap and the notifications on
 * screen, then restarts navigation from the start screen.
 */
fun performLogout(settingsManager: SettingsManager, revoker: TokenRevoker, restartApp: () -> Unit) {
    revoker.revoke(settingsManager.getToken())
    settingsManager.clearSession()
    PushSync.onSignedOut()
    restartApp()
}

@Composable
fun rememberLogout(): () -> Unit {
    val settingsManager = koinInject<SettingsManager>()
    val revoker = koinInject<SessionRevoker>()
    val restartApp = LocalRestartApp.current
    return remember(settingsManager, revoker, restartApp) {
        { performLogout(settingsManager, revoker, restartApp) }
    }
}

/**
 * Signs the user out when the server rejects the saved token (HTTP 401 on an authenticated call:
 * revoked or expired) and explains why. Without this the app stayed "signed in" on screens that
 * could no longer load anything. Place once, at the app root, inside [LocalRestartApp].
 */
@Composable
fun SessionExpiredHandler() {
    val settingsManager = koinInject<SettingsManager>()
    val restartApp = LocalRestartApp.current
    var showNotice by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(settingsManager, restartApp) {
        SessionExpiry.events.collect {
            // Several calls may fail together; only the first one still finds a session to end.
            if (settingsManager.getString(Constants.TOKEN_KEY).isNotEmpty()) {
                settingsManager.clearSession()
                PushSync.onSignedOut()
                restartApp()
                showNotice = true
            }
        }
    }

    if (showNotice) {
        AlertDialog(
            onDismissRequest = { showNotice = false },
            title = { Text(stringResource(Res.string.session_expired_title)) },
            text = { Text(stringResource(Res.string.session_expired_message)) },
            confirmButton = {
                TextButton(onClick = { showNotice = false }) { Text(stringResource(Res.string.ok)) }
            }
        )
    }
}
