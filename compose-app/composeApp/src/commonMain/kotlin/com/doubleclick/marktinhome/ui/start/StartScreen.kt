package com.doubleclick.marktinhome.ui.start

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.core.session.routeFromStart
import com.doubleclick.marktinhome.ui.components.LoadingView
import org.koin.compose.koinInject

/** Root screen: reads the saved session and replaces itself with Main, Onboarding or Login. */
class StartScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val settingsManager: SettingsManager = koinInject()
        LaunchedEffect(Unit) {
            routeFromStart(navigator, settingsManager)
        }
        LoadingView()
    }
}
