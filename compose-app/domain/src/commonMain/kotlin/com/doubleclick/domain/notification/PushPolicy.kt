package com.doubleclick.domain.notification

/** Whether a push that arrives while the app runs is shown as a notification. */
object PushPolicy {

    /**
     * False when nobody is signed in (a push for the previous account), and for a message from the
     * person whose chat is open ([openPeerId]): it is already on screen. Everything else is shown.
     */
    fun shouldShow(event: PushEvent, openPeerId: Long?, signedIn: Boolean): Boolean {
        if (!signedIn) return false
        return !(event is ChatPush && event.senderId == openPeerId)
    }
}
