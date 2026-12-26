package com.doubleclick.marktinhome.core.qr

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// No iOS scanner yet: a stub until the iOS app is built.

@Composable
actual fun QrScannerView(modifier: Modifier, onCode: (String) -> Unit, onUnavailable: () -> Unit): Unit =
    throw NotImplementedError("QR scanner on iOS")
