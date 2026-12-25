package com.doubleclick.marktinhome.core.chat

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The person whose chat is on screen (null: none). The chat sets it while it is shown, so a message
 * from that person is not counted as unread anywhere else.
 */
object OpenChat {
    val peerId = MutableStateFlow<Long?>(null)
}
