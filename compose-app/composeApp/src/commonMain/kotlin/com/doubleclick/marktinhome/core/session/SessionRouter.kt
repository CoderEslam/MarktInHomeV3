package com.doubleclick.marktinhome.core.session

import com.doubleclick.data.SettingsManager

/** Where the app opens, decided from the saved session. */
enum class SessionDestination { Main, Onboarding, Login }

/**
 * Signed in (a saved token) -> Main; otherwise Onboarding until it has been finished once, then Login.
 * The start screen maps each destination to its screen with `navigator.replaceAll(...)`.
 */
fun sessionDestination(settingsManager: SettingsManager): SessionDestination = when {
    settingsManager.getToken().isNotEmpty() -> SessionDestination.Main
    !settingsManager.isOnboardingDone() -> SessionDestination.Onboarding
    else -> SessionDestination.Login
}
