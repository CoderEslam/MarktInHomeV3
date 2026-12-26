package com.doubleclick.marktinhome.core.link

import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The link another app opened us with, waiting to be opened. The platform entry point (Android:
 * MainActivity, on a cold start and in onNewIntent) calls [onOpened]; MainScreen opens [pending]
 * once someone is signed in, then clears it. Sign-out clears it too (PushSync.onSignedOut).
 */
object LinkNavigation {
    val pending = MutableStateFlow<QrTarget?>(null)

    /** A link's text. Anything [QrRouter] does not know is ignored. */
    fun onOpened(url: String) {
        val target = QrRouter.parse(url)
        if (target == QrTarget.Unknown) return
        pending.value = target
    }

    /** A link to my own account: it says "This is your own code." instead of opening a chat with myself. */
    fun isOwnCode(target: QrTarget, myId: Long): Boolean = target is QrTarget.User && target.id == myId
}
