package com.doubleclick.marktinhome.core.session

import cafe.adriel.voyager.navigator.Navigator
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.ui.auth.login.LoginScreen
import com.doubleclick.marktinhome.ui.main.MainScreen
import com.doubleclick.marktinhome.ui.onboarding.OnboardingScreen

/** Where the app opens, decided from the saved session. */
enum class SessionDestination { Main, Onboarding, Login }

/**
 * Signed in (a saved token) -> Main; otherwise Onboarding until it has been finished once, then Login.
 */
fun sessionDestination(settingsManager: SettingsManager): SessionDestination = when {
    settingsManager.getToken().isNotEmpty() -> SessionDestination.Main
    !settingsManager.isOnboardingDone() -> SessionDestination.Onboarding
    else -> SessionDestination.Login
}

/** Start screen: opens the screen [sessionDestination] picks, replacing the whole stack. */
fun routeFromStart(navigator: Navigator, settingsManager: SettingsManager) {
    when (sessionDestination(settingsManager)) {
        SessionDestination.Main -> navigator.replaceAll(MainScreen())
        SessionDestination.Onboarding -> navigator.replaceAll(OnboardingScreen())
        SessionDestination.Login -> navigator.replaceAll(LoginScreen())
    }
}

/** After login / register: the session is saved, so go home and drop the account screens. */
fun routeAfterLogin(navigator: Navigator) {
    navigator.replaceAll(MainScreen())
}
