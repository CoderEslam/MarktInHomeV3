package com.doubleclick.marktinhome.core.media

/** The backend takes videos, voice notes and PDFs up to 50 MB (images: 10 MB, see `MAX_UPLOAD_BYTES`). */
const val MAX_MEDIA_BYTES = 50 * 1024 * 1024

/** A file ready to upload, as it was picked or recorded (`PickedImage` is the same for re-encoded images). */
class PickedFile(val bytes: ByteArray, val fileName: String, val mimeType: String)

/** Opens a system picker; the answer comes to the callbacks it was remembered with. */
fun interface MediaPicker {
    fun launch()
}
