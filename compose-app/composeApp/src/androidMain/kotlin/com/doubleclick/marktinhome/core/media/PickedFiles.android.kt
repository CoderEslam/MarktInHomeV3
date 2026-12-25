package com.doubleclick.marktinhome.core.media

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream

/** What reading a picked file gave: the file, or why there is none (a string-resource key). */
internal sealed interface ReadResult {
    class Picked(val file: PickedFile) : ReadResult
    class Failed(val key: String) : ReadResult
}

/**
 * Reads the file at [uri] if it is one of [allowedTypes] and at most [MAX_MEDIA_BYTES]. The size comes
 * from the provider first, so a file that is too large is refused before any of it is read; a provider
 * that does not tell stops being read past the limit. Call off the main thread.
 */
internal fun readPickedFile(
    resolver: ContentResolver,
    uri: Uri,
    allowedTypes: Set<String>,
    wrongTypeKey: String,
    defaultName: String
): ReadResult {
    val mimeType = resolver.getType(uri)?.lowercase()
    if (mimeType == null || mimeType !in allowedTypes) return ReadResult.Failed(wrongTypeKey)
    var name: String? = null
    var size: Long? = null
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIndex >= 0 && !cursor.isNull(nameIndex)) name = cursor.getString(nameIndex)
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) size = cursor.getLong(sizeIndex)
        }
    }
    if ((size ?: 0L) > MAX_MEDIA_BYTES) return ReadResult.Failed("chat_file_too_large")
    val bytes = try {
        resolver.openInputStream(uri)?.use { it.readAtMost(MAX_MEDIA_BYTES) }
    } catch (_: Exception) {
        null
    } ?: return ReadResult.Failed("file_pick_failed")
    if (bytes.size > MAX_MEDIA_BYTES) return ReadResult.Failed("chat_file_too_large")
    return ReadResult.Picked(PickedFile(bytes, name?.takeIf { it.isNotBlank() } ?: defaultName, mimeType))
}

/** The stream's bytes, stopping one byte past [limit] (so a caller sees it was too long without reading it all). */
private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() <= limit) {
        val read = read(buffer)
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}
