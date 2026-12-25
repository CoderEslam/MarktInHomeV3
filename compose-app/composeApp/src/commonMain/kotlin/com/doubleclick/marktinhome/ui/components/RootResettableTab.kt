package com.doubleclick.marktinhome.ui.components

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.Tab
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen

/**
 * A tab whose own navigation stack goes back to its first screen when the user taps it again
 * while it is already selected.
 */
interface RootResettableTab : Tab {
    fun resetToRoot()
}

/**
 * Pushes [screen] on a tab's navigator. With [reuseExisting] (a notification tap), the same
 * destination already in the stack is shown again instead of stacking a second copy.
 */
fun Navigator.openInTab(screen: Screen, reuseExisting: Boolean) {
    if (reuseExisting && items.any { it.opensSameAs(screen) }) popUntil { it.opensSameAs(screen) }
    else push(screen)
}

/**
 * Whether two screens show the same thing. A chat has a key of its own per copy, so it is found by
 * its person; the orders lists (opened from a notification) the same, by their kind.
 */
internal fun Screen.opensSameAs(other: Screen): Boolean = when {
    this is ChatScreen && other is ChatScreen -> userId == other.userId
    this is MyOrdersScreen && other is MyOrdersScreen -> true
    this is IncomingOrdersScreen && other is IncomingOrdersScreen -> true
    else -> key == other.key
}
