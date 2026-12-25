package com.doubleclick.marktinhome.ui.components

import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.tab.Tab

/**
 * A tab whose own navigation stack goes back to its first screen when the user taps it again
 * while it is already selected.
 */
interface RootResettableTab : Tab {
    fun resetToRoot()
}

/**
 * Pushes [screen] on a tab's navigator. With [reuseExisting], a screen with the same key already in
 * the stack is shown again instead (Voyager keys a screen's models by its key: two copies on one
 * stack would share them).
 */
fun Navigator.openInTab(screen: Screen, reuseExisting: Boolean) {
    if (reuseExisting && items.any { it.key == screen.key }) popUntil { it.key == screen.key }
    else push(screen)
}
