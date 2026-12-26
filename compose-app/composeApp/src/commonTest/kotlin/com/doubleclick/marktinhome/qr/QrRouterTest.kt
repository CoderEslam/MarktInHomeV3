package com.doubleclick.marktinhome.qr

import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class QrRouterTest {

    /** Review Focus 5: only our own scheme with exactly two path parts opens anything. */
    @Test
    fun qrRouting() {
        val rows = listOf(
            "marktinhome://user/12" to QrTarget.User(12),
            " marktinhome://group/abc " to QrTarget.Group("abc"),
            "marktinhome://product/5" to QrTarget.Product("5"),
            "marktinhome://user/-1" to QrTarget.Unknown,
            "marktinhome://user/x" to QrTarget.Unknown,
            "http://evil/user/1" to QrTarget.Unknown,
            // The old app's chat codes.
            "uid123/chat" to QrTarget.Unknown,
            "marktinhome://user/1/extra" to QrTarget.Unknown,
            "" to QrTarget.Unknown,
            // A group id goes into `groups/$id`: only [A-Za-z0-9_-]{1,128}.
            "marktinhome://group/-Nabc_12" to QrTarget.Group("-Nabc_12"),
            "marktinhome://group/.." to QrTarget.Unknown,
            "marktinhome://group/x?y=1" to QrTarget.Unknown,
            "marktinhome://group/%2F" to QrTarget.Unknown,
            "marktinhome://group/" + "a".repeat(129) to QrTarget.Unknown,
            "marktinhome://group/" + "a".repeat(128) to QrTarget.Group("a".repeat(128)),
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
