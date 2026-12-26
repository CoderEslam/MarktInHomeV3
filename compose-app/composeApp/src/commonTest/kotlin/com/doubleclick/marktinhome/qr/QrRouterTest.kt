package com.doubleclick.marktinhome.qr

import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class QrRouterTest {

    /** Review Focus 5: our own scheme and the old web links open things, with exactly the known path shapes; anything else is Unknown. */
    @Test
    fun qrRouting() {
        val rows = listOf(
            "marktinhome://user/12" to QrTarget.User(12),
            " marktinhome://group/7 " to QrTarget.Group("7"),
            " marktinhome://group/abc " to QrTarget.Legacy("group", "abc"),
            "marktinhome://product/5" to QrTarget.Product("5"),
            "marktinhome://user/-1" to QrTarget.Unknown,
            "marktinhome://user/x" to QrTarget.Legacy("user", "x"),
            "marktinhome://user/0" to QrTarget.Unknown,
            "http://evil/user/1" to QrTarget.Unknown,
            // The old app's chat codes.
            "uid123/chat" to QrTarget.Legacy("user", "uid123"),
            "marktinhome://user/1/extra" to QrTarget.Unknown,
            "" to QrTarget.Unknown,
            // A key goes into the request path: only [A-Za-z0-9_:-]{1,128}; a non-numeric group key goes through Legacy.
            "marktinhome://group/-Nabc_12" to QrTarget.Legacy("group", "-Nabc_12"),
            "marktinhome://group/.." to QrTarget.Unknown,
            "marktinhome://group/x?y=1" to QrTarget.Unknown,
            "marktinhome://group/%2F" to QrTarget.Unknown,
            "marktinhome://group/" + "a".repeat(129) to QrTarget.Unknown,
            "marktinhome://group/" + "a".repeat(128) to QrTarget.Legacy("group", "a".repeat(128)),
            // Stage 5: posts, old keys, web links and the old app's codes.
            "marktinhome://group/1/post/3" to QrTarget.Post(3),
            "https://www.market.doubleclick.com/product/-Nprod123" to QrTarget.Legacy("product", "-Nprod123"),
            "HTTPS://Market.DoubleClick.com/product/5" to QrTarget.Product("5"),
            "https://www.market.doubleclick.com/group/uidA:1650000000000?x=1" to
                QrTarget.Legacy("group", "uidA:1650000000000"),
            "https://www.market.doubleclick.com/uidA:1650000000000/-Npost:1650000000001" to
                QrTarget.Legacy("post", "-Npost:1650000000001"),
            "uidA/chat" to QrTarget.Legacy("user", "uidA"),
            "uidA:1650000000000/group" to QrTarget.Legacy("group", "uidA:1650000000000"),
            "https://www.market.doubleclick.com/product/NoUrl" to QrTarget.Unknown,
            "https://evil.com/product/5" to QrTarget.Unknown,
            "https://www.market.doubleclick.com/product/a%2Fb" to QrTarget.Unknown,
            "marktinhome://group/../x" to QrTarget.Unknown,
            "marktinhome://group/1/post/x/y" to QrTarget.Unknown,
            "marktinhome://group/gA/post/-Np1" to QrTarget.Legacy("post", "-Np1"),
            "http://market.doubleclick.com/user/9#top" to QrTarget.User(9),
        )
        rows.forEach { (text, expected) ->
            assertEquals(expected, QrRouter.parse(text), "parse(\"$text\")")
        }
        assertEquals("marktinhome://user/7", QrRouter.userCode(7))
    }

    @Test
    fun myCodeReadsBackAsMe() {
        assertEquals(QrTarget.User(42), QrRouter.parse(QrRouter.userCode(42)))
    }
}
