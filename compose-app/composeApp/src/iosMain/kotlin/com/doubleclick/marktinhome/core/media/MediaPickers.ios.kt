package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import com.doubleclick.domain.model.chat.ContactCard

// No iOS pickers yet: they are stubs until the iOS app is built.

@Composable
actual fun rememberVideoPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker =
    MediaPicker { throw NotImplementedError("Video picker on iOS") }

@Composable
actual fun rememberPdfPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker =
    MediaPicker { throw NotImplementedError("PDF picker on iOS") }

@Composable
actual fun rememberContactPicker(onPicked: (ContactCard) -> Unit, onFailed: (String) -> Unit): MediaPicker =
    MediaPicker { throw NotImplementedError("Contact picker on iOS") }
