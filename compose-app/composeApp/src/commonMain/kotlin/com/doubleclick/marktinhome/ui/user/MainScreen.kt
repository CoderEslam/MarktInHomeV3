package com.doubleclick.marktinhome.ui.user

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import org.koin.compose.koinInject
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import cafe.adriel.voyager.navigator.tab.TabNavigator
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.link.LinkNavigation
import com.doubleclick.marktinhome.core.push.NotificationDestination
import com.doubleclick.marktinhome.core.push.NotificationPermissionRequester
import com.doubleclick.marktinhome.core.push.PushNavigation
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.drawer_title
import com.doubleclick.marktinhome.generated.resources.retry
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.cart.rememberCartItemCount
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.products.ProductsScreen
import com.doubleclick.marktinhome.ui.user.tabs.CartTab
import com.doubleclick.marktinhome.ui.user.tabs.GroupsTab
import com.doubleclick.marktinhome.ui.user.tabs.HomeTab
import com.doubleclick.marktinhome.ui.user.tabs.ProfileTab
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Opens the categories drawer; provided by [MainScreen] for the screens inside its tabs. */
val LocalOpenDrawer = staticCompositionLocalOf<() -> Unit> { {} }

private val tabs = listOf(HomeTab, CartTab, GroupsTab, ProfileTab)

/**
 * The signed-in app: a bottom bar of tabs (Home, Cart, Groups, Profile) and a categories drawer.
 * Each tab has its own navigator, so screens opened from a tab keep the bottom bar. A tapped
 * notification opens here: a chat in the Home tab, an orders list in the Profile tab.
 */
class MainScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<MainViewModel>()
        val state by viewModel.state.collectAsState()
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        // Units in the cart, shown on the Cart tab; reloads after every cart change.
        val cartCount = rememberCartItemCount()
        val settingsManager: SettingsManager = koinInject()
        // A one-off message (a link to my own account opens nothing), shown over the tabs.
        var linkMessage by remember { mutableStateOf("") }

        TabNavigator(HomeTab) {
            val tabNavigator = LocalTabNavigator.current
            // A tapped notification. MainScreen exists only while someone is signed in, so a tap
            // that came before sign-in waits in PushNavigation until then (logout drops it).
            val pushDestination by PushNavigation.pending.collectAsState()
            LaunchedEffect(pushDestination) {
                val destination = pushDestination ?: return@LaunchedEffect
                PushNavigation.pending.value = null
                when (destination) {
                    is NotificationDestination.Chat -> {
                        tabNavigator.current = HomeTab
                        HomeTab.open(ChatScreen(destination.userId), reuseExisting = true)
                    }
                    NotificationDestination.IncomingOrders, NotificationDestination.MyOrders -> {
                        tabNavigator.current = ProfileTab
                        ProfileTab.open(
                            if (destination == NotificationDestination.IncomingOrders) IncomingOrdersScreen() else MyOrdersScreen()
                        )
                        // A list already open in the tab reloads (the push is only a hint).
                        OrderUpdates.pushed()
                    }
                }
            }
            // A link another app opened us with: on top of the Home tab, whatever tab was open. Like a
            // tapped notification, one that came before sign-in waits in LinkNavigation (logout drops it).
            val linkTarget by LinkNavigation.pending.collectAsState()
            LaunchedEffect(linkTarget) {
                val target = linkTarget ?: return@LaunchedEffect
                LinkNavigation.pending.value = null
                if (LinkNavigation.isOwnCode(target, settingsManager.getUser().id)) {
                    linkMessage = "qr_own_code"
                    return@LaunchedEffect
                }
                val screen = target.toScreen() ?: return@LaunchedEffect
                tabNavigator.current = HomeTab
                HomeTab.open(screen)
            }
            // Signed in: a good moment to ask for the notification permission (once; a "no" is final).
            LaunchedEffect(Unit) {
                NotificationPermissionRequester.requestIfNeeded()
            }
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        Text(
                            stringResource(Res.string.drawer_title),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(Dimens.screenPadding)
                        )
                        if (state.error.isNotEmpty()) {
                            Column(Modifier.padding(Dimens.screenPadding)) {
                                Text(
                                    state.error.getErrorMessage(isError = true),
                                    color = MaterialTheme.colorScheme.error
                                )
                                TextButton(onClick = { viewModel.onEvent(MainEvent.Reload) }) {
                                    Text(stringResource(Res.string.retry))
                                }
                            }
                        }
                        LazyColumn {
                            items(state.categories, key = { it.id }) { category ->
                                NavigationDrawerItem(
                                    label = { Text(category.name) },
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        tabNavigator.current = HomeTab
                                        HomeTab.open(ProductsScreen(parentCategoryId = category.id))
                                    },
                                    modifier = Modifier.padding(horizontal = Dimens.spaceSm)
                                )
                            }
                        }
                    }
                }
            ) {
                CompositionLocalProvider(LocalOpenDrawer provides { scope.launch { drawerState.open() } }) {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                tabs.forEach { tab ->
                                    NavigationBarItem(
                                        // By key: a tab restored with the activity is compared as the same tab.
                                        selected = tabNavigator.current.key == tab.key,
                                        onClick = {
                                            // Tapping the open tab again takes it back to its first screen;
                                            // so does coming back to Home from another tab.
                                            if (tab.key == tabNavigator.current.key) tab.resetToRoot()
                                            else if (tab == HomeTab) HomeTab.selectedFromAnotherTab()
                                            tabNavigator.current = tab
                                        },
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (tab == CartTab && cartCount > 0) Badge { Text(cartCount.toString()) }
                                                }
                                            ) {
                                                Icon(
                                                    painter = tab.options.icon!!,
                                                    contentDescription = null
                                                )
                                            }
                                        },
                                        label = { Text(tab.options.title) }
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding)) {
                            CurrentTab()
                            MessageSnackbar(
                                message = linkMessage.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                                onShown = { linkMessage = "" },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}
