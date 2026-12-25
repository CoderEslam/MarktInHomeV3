package com.doubleclick.marktinhome.ui.user.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import cafe.adriel.voyager.transitions.SlideTransition
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.tab_home
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.ui.components.RootResettableTab
import com.doubleclick.marktinhome.ui.user.screens.home.HomeScreen
import org.jetbrains.compose.resources.stringResource

object HomeTab : RootResettableTab {
    // A screen another part of the shell (the drawer) wants opened inside this tab.
    private var pendingScreen by mutableStateOf<Screen?>(null)

    fun open(screen: Screen) {
        pendingScreen = screen
    }

    // Bumped when the tab is tapped while already open.
    private var resetRequests by mutableIntStateOf(0)

    override fun resetToRoot() {
        resetRequests++
    }

    override val options: TabOptions
        @Composable
        get() {
            val title = stringResource(Res.string.tab_home)
            val icon = rememberVectorPainter(AppIcons.Home)
            // Keyed on the title so the label follows a language change.
            return remember(title, icon) { TabOptions(index = 0u, title = title, icon = icon) }
        }

    @Composable
    override fun Content() {
        Navigator(HomeScreen()) { navigator ->
            // The tab keeps its stack while another tab is open, so coming back (or tapping the
            // tab again) goes to its first screen.
            LaunchedEffect(resetRequests) {
                if (navigator.canPop) navigator.popUntilRoot()
            }
            LaunchedEffect(pendingScreen) {
                pendingScreen?.let {
                    pendingScreen = null
                    navigator.push(it)
                }
            }
            SlideTransition(navigator)
        }
    }
}
