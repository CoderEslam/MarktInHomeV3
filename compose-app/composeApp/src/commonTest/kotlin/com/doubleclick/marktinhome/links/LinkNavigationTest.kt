package com.doubleclick.marktinhome.links

import com.doubleclick.marktinhome.core.link.LinkNavigation
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LinkNavigationTest {

    @AfterTest
    fun tearDown() {
        LinkNavigation.pending.value = null
    }

    @Test
    fun unknownIsIgnored() {
        LinkNavigation.onOpened("https://example.com/product/1")
        LinkNavigation.onOpened("https://www.market.doubleclick.com/NoUrl")
        assertNull(LinkNavigation.pending.value)
    }

    @Test
    fun linkWaitsForSignIn() {
        // Nobody is signed in: MainScreen is not showing, so nothing collects and nothing clears it.
        LinkNavigation.onOpened("marktinhome://product/5")
        assertEquals(QrTarget.Product("5"), LinkNavigation.pending.value)
        LinkNavigation.onOpened("https://www.market.doubleclick.com/product/-Nabc_12")
        assertEquals(QrTarget.Legacy("product", "-Nabc_12"), LinkNavigation.pending.value)
    }

    @Test
    fun ownUserLinkIsOwnCode() {
        // A numeric user link to me opens no chat; any other target does.
        assertTrue(LinkNavigation.isOwnCode(QrTarget.User(7), myId = 7))
        assertFalse(LinkNavigation.isOwnCode(QrTarget.User(8), myId = 7))
        assertFalse(LinkNavigation.isOwnCode(QrTarget.Product("7"), myId = 7))
        assertFalse(LinkNavigation.isOwnCode(QrTarget.Legacy("user", "uidA"), myId = 7))
    }

    @Test
    fun signOutDropsPendingLink() {
        LinkNavigation.onOpened("marktinhome://user/3")
        PushSync.onSignedOut()
        assertNull(LinkNavigation.pending.value)
    }
}
