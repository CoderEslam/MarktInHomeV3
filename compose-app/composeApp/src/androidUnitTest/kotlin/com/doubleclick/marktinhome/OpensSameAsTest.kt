package com.doubleclick.marktinhome

import com.doubleclick.marktinhome.ui.components.opensSameAs
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersScreen
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OpensSameAsTest {

    @Test
    fun twoOrdersListsOfOneKindAreTheSameWhateverTheirKeys() {
        assertTrue(MyOrdersScreen().opensSameAs(MyOrdersScreen()))
        assertTrue(IncomingOrdersScreen().opensSameAs(IncomingOrdersScreen()))
    }

    @Test
    fun differentOrdersListsAreNotTheSame() {
        assertFalse(MyOrdersScreen().opensSameAs(IncomingOrdersScreen()))
        assertFalse(IncomingOrdersScreen().opensSameAs(MyOrdersScreen()))
    }

    @Test
    fun chatsMatchByPerson() {
        assertTrue(ChatScreen(userId = 7).opensSameAs(ChatScreen(userId = 7)))
        assertFalse(ChatScreen(userId = 7).opensSameAs(ChatScreen(userId = 8)))
    }
}
