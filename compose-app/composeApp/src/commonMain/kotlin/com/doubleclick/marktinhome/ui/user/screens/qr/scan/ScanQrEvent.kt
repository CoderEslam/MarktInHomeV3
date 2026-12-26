package com.doubleclick.marktinhome.ui.user.screens.qr.scan

sealed interface ScanQrEvent {
    /** The camera read a code (again on every frame it stays in view). */
    data class Code(val text: String) : ScanQrEvent
    data object NavigationHandled : ScanQrEvent
    data class ShowMessage(val message: String) : ScanQrEvent
    data object ClearMessage : ScanQrEvent
    data object CameraUnavailable : ScanQrEvent
}
