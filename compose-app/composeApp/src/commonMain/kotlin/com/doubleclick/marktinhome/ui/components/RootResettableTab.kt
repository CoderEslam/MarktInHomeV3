package com.doubleclick.marktinhome.ui.components

import cafe.adriel.voyager.navigator.tab.Tab

/**
 * A tab whose own navigation stack goes back to its first screen when the user taps it again
 * while it is already selected.
 */
interface RootResettableTab : Tab {
    fun resetToRoot()
}
