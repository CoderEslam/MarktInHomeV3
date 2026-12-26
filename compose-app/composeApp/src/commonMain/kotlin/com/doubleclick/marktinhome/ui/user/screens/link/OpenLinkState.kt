package com.doubleclick.marktinhome.ui.user.screens.link

import com.doubleclick.marktinhome.core.qr.QrTarget

data class OpenLinkState(
    val isLoading: Boolean = true,
    /** A string-resource key or server text; show it with `getErrorMessage`. Empty when there is none. */
    val error: String = "",
    /** The link points to nothing (404). */
    val gone: Boolean = false,
    /** The link is my own account's. */
    val ownCode: Boolean = false,
    /** Where to go: the screen opens it once, then sends NavigationHandled. */
    val open: QrTarget? = null
)
