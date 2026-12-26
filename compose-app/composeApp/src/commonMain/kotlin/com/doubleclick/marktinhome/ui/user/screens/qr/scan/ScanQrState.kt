package com.doubleclick.marktinhome.ui.user.screens.qr.scan

import com.doubleclick.marktinhome.core.qr.QrTarget

data class ScanQrState(
    /** A code is being handled (or its message shown): further codes are ignored until it ends. */
    val isHandling: Boolean = false,
    /** Looking up the user of a scanned code. */
    val isLoading: Boolean = false,
    /** Where to go: the screen opens it once, then sends NavigationHandled. */
    val open: QrTarget? = null,
    /** A string-resource key or server text; show it with `getErrorMessage`. */
    val message: String = "",
    /** No camera, or it couldn't be opened. */
    val cameraUnavailable: Boolean = false
)
