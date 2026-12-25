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
import com.doubleclick.marktinhome.ui.components.openInTab
import com.doubleclick.marktinhome.ui.user.screens.home.HomeScreen
import org.jetbrains.compose.resources.stringResource

data object HomeTab : RootResettableTab {
    // The tab navigator saves its tabs with the activity: a restored tab must be this object again
    // (Java serialization would make a second instance), or the bottom bar shows no tab selected.
    private fun readResolve(): Any = HomeTab

    // A screen another part of the shell (the drawer, a notification tap) wants opened inside this tab.
    private var pendingScreen by mutableStateOf<Screen?>(null)
    private var reusePendingScreen = false

    /**
     * Opens [screen] in this tab. With [reuseExisting] (a notification tap), the same chat already in
     * the tab is shown again instead of stacking a second copy.
     */
    fun open(screen: Screen, reuseExisting: Boolean = false) {
        reusePendingScreen = reuseExisting
        pendingScreen = screen
    }

    // Bumped when the tab is tapped while already open.
    private var resetRequests by mutableIntStateOf(0)

    override fun resetToRoot() {
        resetRequests++
    }

    // Set by the bottom bar when the user switches here from another tab. A first composition without
    // it (the app starting, or the activity recreated after a picker) keeps the restored stack.
    private var returnToRoot = false

    /** The user switched to Home from another tab: it shows its first screen again. */
    fun selectedFromAnotherTab() {
        returnToRoot = true
    }

    /** True once after [selectedFromAnotherTab]. */
    internal fun takeReturnToRoot(): Boolean = returnToRoot.also { returnToRoot = false }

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
            // The tab keeps its stack while another tab is open; the user coming back to it from
            // another tab (or tapping it again) goes to its first screen.
            val seen = remember { resetRequests }
            LaunchedEffect(resetRequests) {
                val returning = takeReturnToRoot()
                if ((returning || resetRequests != seen) && navigator.canPop) navigator.popUntilRoot()
            }
            LaunchedEffect(pendingScreen) {
                pendingScreen?.let { screen ->
                    pendingScreen = null
                    navigator.openInTab(screen, reusePendingScreen)
                }
            }
            SlideTransition(navigator)
        }
    }
}
