package com.doubleclick.marktinhome.core.image

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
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
import java.io.ByteArrayOutputStream

@Composable
actual fun rememberImagePicker(onPicked: (PickedImage) -> Unit, onFailed: (String) -> Unit): ImagePicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestFailed by rememberUpdatedState(onFailed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                // Decoding and compressing a camera photo is heavy: off the main thread.
                val bytes = withContext(Dispatchers.Default) { runCatching { encodeAsJpeg(resolver, uri) }.getOrNull() }
                when {
                    bytes == null -> latestFailed("image_pick_failed")
                    bytes.size > MAX_UPLOAD_BYTES -> latestFailed("image_too_large")
                    else -> latestPicked(PickedImage(bytes, "avatar.jpg", "image/jpeg"))
                }
            }
        }
    }
    return remember(launcher) {
        ImagePicker {
            try {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            } catch (_: ActivityNotFoundException) {
                // No photo picker or gallery on the device.
                latestFailed("image_pick_unavailable")
            }
        }
    }
}

/** Decodes any format the device can read (HEIC included), scales it down, and writes it as a JPEG. */
internal fun encodeAsJpeg(resolver: ContentResolver, uri: Uri): ByteArray {
    val bitmap = decode(resolver, uri)
    // JPEG has no transparency: put the image on white, as a PNG avatar would look in the app.
    val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
    Canvas(flat).apply {
        drawColor(Color.WHITE)
        drawBitmap(bitmap, 0f, 0f, null)
    }
    return ByteArrayOutputStream().use { out ->
        check(flat.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) { "JPEG encoding failed" }
        out.toByteArray()
    }
}

private fun decode(resolver: ContentResolver, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= 28) {
        // ImageDecoder applies the EXIF rotation itself.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val (w, h) = scaledDimensions(info.size.width, info.size.height)
            decoder.setTargetSize(w, h)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: error("Cannot read the image")
    val (w, h) = scaledDimensions(decoded.width, decoded.height)
    val scaled = if (w != decoded.width) Bitmap.createScaledBitmap(decoded, w, h, true) else decoded
    return rotated(resolver, uri, scaled)
}

private fun rotated(resolver: ContentResolver, uri: Uri, bitmap: Bitmap): Bitmap {
    if (Build.VERSION.SDK_INT < 24) return bitmap
    val orientation = resolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: return bitmap
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
}
