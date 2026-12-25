package com.doubleclick.marktinhome.core.push

/**
 * Asks for the OS notification permission at a sensible moment (signed in, on MainScreen), once.
 * The platform entry point installs [request] (Android: MainActivity, POST_NOTIFICATIONS on 13+).
 * Declining is respected: it is never asked again, and the app works the same without
 * notifications.
 */
object NotificationPermissionRequester {
    var request: (() -> Unit)? = null

    fun requestIfNeeded() {
        request?.invoke()
    }
}
