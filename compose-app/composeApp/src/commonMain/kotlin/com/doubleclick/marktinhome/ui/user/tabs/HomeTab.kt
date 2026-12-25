package com.doubleclick.marktinhome.ui.user.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabOptions
import cafe.adriel.voyager.transitions.SlideTransition
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.tab_home
import com.doubleclick.marktinhome.ui.user.screens.home.HomeScreen
import org.jetbrains.compose.resources.stringResource

object HomeTab : Tab {
    override val options: TabOptions
        @Composable
        get() {
            val title = stringResource(Res.string.tab_home)
            // Keyed on the title so the label follows a language change.
            return remember(title) { TabOptions(index = 0u, title = title) }
        }

    @Composable
    override fun Content() {
        Navigator(HomeScreen()) { SlideTransition(it) }
    }
}
