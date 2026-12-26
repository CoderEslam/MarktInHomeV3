package com.doubleclick.marktinhome.core.image

import androidx.compose.runtime.Composable

/** Opens the system gallery for several photos; the answer comes to the callbacks of [rememberImagesPicker]. */
fun interface ImagesPicker {
    fun launch()
}

/**
 * Gallery picker for up to [maxCount] photos at once (the system picker takes at least 2). Each one is
 * re-encoded like [rememberImagePicker]'s (JPEG, quality [JPEG_QUALITY], longest side at most
 * [MAX_IMAGE_SIDE]) and they go to [onPicked] in the order chosen; a photo that cannot be read or is
 * too large is left out and reported to [onFailed] as a string-resource key. Photos past [maxCount]
 * are cut before any is decoded (`post_too_many_photos`).
 * Android: `ActivityResultContracts.PickMultipleVisualMedia(maxCount)`.
 */
@Composable
expect fun rememberImagesPicker(
    maxCount: Int,
    onPicked: (List<PickedImage>) -> Unit,
    onFailed: (String) -> Unit
): ImagesPicker
