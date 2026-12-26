package com.doubleclick.marktinhome.core.qr

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The camera preview, reading QR codes: [onCode] gets each code's text on the main thread (the same
 * code again on every frame it stays in view, so the caller ignores repeats). [onUnavailable] is
 * called when the device has no camera or it can't be opened. Needs the camera permission already.
 * Android: CameraX + ML Kit barcode scanning.
 */
@Composable
expect fun QrScannerView(modifier: Modifier, onCode: (String) -> Unit, onUnavailable: () -> Unit)
