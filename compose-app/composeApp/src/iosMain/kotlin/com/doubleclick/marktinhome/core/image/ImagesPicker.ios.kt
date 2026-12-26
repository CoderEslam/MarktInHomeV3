package com.doubleclick.marktinhome.core.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** There is no iOS gallery picker yet: tapping reports that picking is unavailable. */
@Composable
actual fun rememberImagesPicker(
    maxCount: Int,
    onPicked: (List<PickedImage>) -> Unit,
    onFailed: (String) -> Unit
): ImagesPicker = remember(onFailed) { ImagesPicker { onFailed("image_pick_unavailable") } }
