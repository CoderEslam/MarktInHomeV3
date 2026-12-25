package com.doubleclick.marktinhome.core.image

import androidx.compose.runtime.Composable

/** Largest side, in pixels, of a picked image after it is re-encoded. */
const val MAX_IMAGE_SIDE = 1600

/** JPEG quality of a re-encoded image. */
const val JPEG_QUALITY = 85

/** The backend refuses uploads above 10 MB. */
const val MAX_UPLOAD_BYTES = 10 * 1024 * 1024

/** An image ready to upload: always JPEG bytes, whatever format the user picked (HEIC, WebP...). */
class PickedImage(val bytes: ByteArray, val fileName: String, val mimeType: String)

/** Opens the system gallery; the answer comes to the callbacks of [rememberImagePicker]. */
fun interface ImagePicker {
    fun launch()
}

/**
 * Gallery picker for one image. The chosen image is re-encoded to JPEG (quality [JPEG_QUALITY],
 * longest side at most [MAX_IMAGE_SIDE]) and handed to [onPicked]; problems go to [onFailed] as
 * string-resource keys. Android: `ActivityResultContracts.PickVisualMedia`.
 */
@Composable
expect fun rememberImagePicker(onPicked: (PickedImage) -> Unit, onFailed: (String) -> Unit): ImagePicker

/** Size after scaling so the longest side is at most [maxSide]; never enlarges, never below 1 px. */
fun scaledDimensions(width: Int, height: Int, maxSide: Int = MAX_IMAGE_SIDE): Pair<Int, Int> {
    val longest = maxOf(width, height)
    if (longest <= maxSide) return width to height
    val factor = maxSide.toDouble() / longest
    return maxOf(1, (width * factor).toInt()) to maxOf(1, (height * factor).toInt())
}
