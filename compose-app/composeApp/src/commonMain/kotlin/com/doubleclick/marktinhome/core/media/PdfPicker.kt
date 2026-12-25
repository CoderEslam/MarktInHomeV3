package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable

/**
 * Document picker for one PDF of at most [MAX_MEDIA_BYTES] (the size is checked before the file is read).
 * Problems go to [onFailed] as string-resource keys. Android: `OpenDocument("application/pdf")`.
 */
@Composable
expect fun rememberPdfPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker
