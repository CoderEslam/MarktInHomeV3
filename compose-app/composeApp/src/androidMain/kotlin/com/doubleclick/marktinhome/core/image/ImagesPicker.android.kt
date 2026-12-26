package com.doubleclick.marktinhome.core.image

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberImagesPicker(
    maxCount: Int,
    onPicked: (List<PickedImage>) -> Unit,
    onFailed: (String) -> Unit
): ImagesPicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestFailed by rememberUpdatedState(onFailed)
    // The system picker refuses a limit below 2, and the older fallback picker has no limit at all:
    // the photos past [maxCount] are cut below, before any of them is decoded.
    val contract = remember(maxCount) { ActivityResultContracts.PickMultipleVisualMedia(maxCount.coerceAtLeast(2)) }
    val launcher = rememberLauncherForActivityResult(contract) { picked ->
        val uris = picked.take(maxCount.coerceAtLeast(0))
        val cut = uris.size < picked.size
        if (uris.isEmpty() && cut) latestFailed("post_too_many_photos")
        if (uris.isNotEmpty()) {
            scope.launch {
                // Decoding and compressing camera photos is heavy: off the main thread, one by one.
                val encoded = withContext(Dispatchers.Default) {
                    uris.map { uri -> runCatching { encodeAsJpeg(resolver, uri) }.getOrNull() }
                }
                val photos = encoded.mapIndexedNotNull { index, bytes ->
                    bytes?.takeIf { it.size <= MAX_UPLOAD_BYTES }?.let { PickedImage(it, "photo_${index + 1}.jpg", "image/jpeg") }
                }
                when {
                    encoded.any { it == null } -> latestFailed("image_pick_failed")
                    photos.size < encoded.size -> latestFailed("image_too_large")
                    cut -> latestFailed("post_too_many_photos")
                }
                if (photos.isNotEmpty()) latestPicked(photos)
            }
        }
    }
    return remember(launcher) {
        ImagesPicker {
            try {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                // No photo picker or gallery on the device.
                latestFailed("image_pick_unavailable")
            }
        }
    }
}
