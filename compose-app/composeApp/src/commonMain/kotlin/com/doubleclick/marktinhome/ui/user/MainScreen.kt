package com.doubleclick.marktinhome.ui.user

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.drawer_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.tabs.CartTab
import com.doubleclick.marktinhome.ui.user.tabs.GroupsTab
import com.doubleclick.marktinhome.ui.user.tabs.HomeTab
import com.doubleclick.marktinhome.ui.user.tabs.ProfileTab
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Opens the categories drawer; provided by [MainScreen] for the screens inside its tabs. */
val LocalOpenDrawer = staticCompositionLocalOf<() -> Unit> { {} }

private val tabs = listOf(HomeTab, CartTab, GroupsTab, ProfileTab)

private fun Tab.glyph() = when (this) {
    HomeTab -> "⌂"
    CartTab -> "🛒"
    GroupsTab -> "👥"
    else -> "👤"
}

/** The signed-in app: a bottom bar of tabs (Home, Cart, Groups, Profile) and a categories drawer. */
class MainScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<MainViewModel>()
        val state by viewModel.state.collectAsState()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Text(
                        stringResource(Res.string.drawer_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(Dimens.screenPadding)
                    )
                    LazyColumn {
                        items(state.categories, key = { it.id }) { category ->
                            NavigationDrawerItem(
                                label = { Text(category.name) },
                                selected = false,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    navigator.openCategory(category.id)
                                },
                                modifier = Modifier.padding(horizontal = Dimens.spaceSm)
                            )
                        }
                    }
                }
            }
        ) {
            CompositionLocalProvider(
                LocalOpenDrawer provides { scope.launch { drawerState.open() } },
                LocalAppNavigator provides navigator
            ) {
                TabNavigator(HomeTab) {
                    val tabNavigator = LocalTabNavigator.current
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                tabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = tabNavigator.current == tab,
                                        onClick = { tabNavigator.current = tab },
                                        icon = { Text(tab.glyph()) },
                                        label = { Text(tab.options.title) }
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding)) { CurrentTab() }
                    }
                }
            }
        }
    }
}
