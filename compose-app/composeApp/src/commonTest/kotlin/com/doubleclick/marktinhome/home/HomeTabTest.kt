package com.doubleclick.marktinhome.home

import com.doubleclick.marktinhome.ui.user.tabs.HomeTab
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeTabTest {

    /**
     * Home goes back to its first screen when the user switches to it from another tab, never on a
     * plain first composition: after the activity is recreated (a picker under "Don't keep
     * activities"), the restored stack stays.
     */
    @Test
    fun homeReturnsToItsFirstScreenOnlyWhenTheUserComesBack() {
        assertFalse(HomeTab.takeReturnToRoot())

        HomeTab.selectedFromAnotherTab()
        assertTrue(HomeTab.takeReturnToRoot())
        // Once: the next composition (a restore) keeps the stack.
        assertFalse(HomeTab.takeReturnToRoot())
    }
}
