package com.doubleclick.marktinhome.ui.user.tabs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import cafe.adriel.voyager.transitions.SlideTransition
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.tab_groups
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.ui.components.RootResettableTab
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsScreen
import org.jetbrains.compose.resources.stringResource

data object GroupsTab : RootResettableTab {
    // The tab navigator saves its tabs with the activity: a restored tab must be this object again
    // (Java serialization would make a second instance), or the bottom bar shows no tab selected.
    private fun readResolve(): Any = GroupsTab

    // Bumped when the tab is tapped while already open.
    private var resetRequests by mutableIntStateOf(0)

    override fun resetToRoot() {
        resetRequests++
    }

    override val options: TabOptions
        @Composable
        get() {
            val title = stringResource(Res.string.tab_groups)
            val icon = rememberVectorPainter(AppIcons.Groups)
            // Keyed on the title so the label follows a language change.
            return remember(title, icon) { TabOptions(index = 2u, title = title, icon = icon) }
        }

    @Composable
    override fun Content() {
        Navigator(GroupsScreen()) { navigator ->
            // The tab keeps its stack while another tab is open; only a tap on the open tab resets it.
            val seen = remember { resetRequests }
            LaunchedEffect(resetRequests) {
                if (resetRequests != seen && navigator.canPop) navigator.popUntilRoot()
            }
            SlideTransition(navigator)
        }
    }
}
