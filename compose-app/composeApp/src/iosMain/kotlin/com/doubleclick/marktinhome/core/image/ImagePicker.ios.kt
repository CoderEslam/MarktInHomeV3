package com.doubleclick.marktinhome.core.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** There is no iOS gallery picker yet: tapping reports that picking is unavailable. */
@Composable
actual fun rememberImagePicker(onPicked: (PickedImage) -> Unit, onFailed: (String) -> Unit): ImagePicker =
    remember(onFailed) { ImagePicker { onFailed("image_pick_unavailable") } }
