package com.doubleclick.marktinhome

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.navigator.CurrentScreen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.bottomSheet.BottomSheetNavigator
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.core.chat.ChatSocketLifecycle
import com.doubleclick.marktinhome.core.di.initializeKoin
import com.doubleclick.marktinhome.core.session.LocalRestartApp
import com.doubleclick.marktinhome.core.session.SessionExpiredHandler
import com.doubleclick.marktinhome.theme.AppTheme
import com.doubleclick.marktinhome.ui.start.StartScreen
import org.koin.compose.koinInject

// Voyager's BottomSheetNavigator takes Material 2's experimental sheet API.
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun App() {
    try {
        initializeKoin()
    } catch (e: RuntimeException) {
        println(e.message)
    } catch (e: Exception) {
        println(e.message)
    }
    AppTheme {
        BottomSheetNavigator(
            // One place keeps every screen clear of the status/navigation bars, display cutouts
            // and the keyboard. Inner imePadding()/navigationBarsPadding() calls add nothing.
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Bumped on logout: a new key recreates the root Navigator, disposing every
            // screen model of the previous session. Saved, so a recreated activity finds the
            // navigator state it saved under the same key.
            var session by rememberSaveable { mutableIntStateOf(0) }
            val settingsManager = koinInject<SettingsManager>()
            CompositionLocalProvider(LocalRestartApp provides { session++ }) {
                key(session) {
                    Navigator(screen = StartScreen()) {
                        CurrentScreen()
                    }
                    // Signed in: the live chat socket follows the app's foreground; it closes with the session.
                    val token by remember { settingsManager.getTokenFlow() }.collectAsState()
                    if (!token.isNullOrEmpty()) {
                        ChatSocketLifecycle()
                    }
                }
                // Outside key(session): it restarts the navigator on a 401 and must survive that.
                SessionExpiredHandler()
            }
        }
    }
}
