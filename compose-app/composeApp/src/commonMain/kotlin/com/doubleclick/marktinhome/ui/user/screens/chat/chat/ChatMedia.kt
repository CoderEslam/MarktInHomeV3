package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.marktinhome.core.image.MAX_UPLOAD_BYTES
import com.doubleclick.marktinhome.core.media.MAX_MEDIA_BYTES
import com.doubleclick.marktinhome.map.formatCoordinate
import kotlinx.serialization.json.Json

// The chat's media rules (the backend's limits), kept out of ChatViewModel so they are tested on their own.

/** The types whose message is an upload: the bubble shows "Uploading…" until it has its media. */
val UPLOADED_TYPES = setOf(MessageType.IMAGE, MessageType.VIDEO, MessageType.VOICE, MessageType.FILE)

/**
 * Why a picked or recorded file of [size] bytes cannot be sent as [type], as a string-resource key;
 * null when it can. Videos are MP4 only, voice is audio, files are PDFs only, all at most 50 MB
 * (images 10 MB).
 */
fun mediaProblem(type: MessageType, mimeType: String, size: Int): String? {
    val mime = mimeType.lowercase()
    val fits = when (type) {
        MessageType.IMAGE -> mime.startsWith("image/")
        MessageType.VIDEO -> mime == "video/mp4"
        MessageType.VOICE -> mime.startsWith("audio/")
        MessageType.FILE -> mime == "application/pdf"
        else -> false
    }
    return when {
        !fits && type == MessageType.VIDEO -> "chat_video_unsupported"
        !fits && type == MessageType.FILE -> "chat_pdf_only"
        !fits -> "chat_file_unsupported"
        size > (if (type == MessageType.IMAGE) MAX_UPLOAD_BYTES else MAX_MEDIA_BYTES) -> "chat_file_too_large"
        else -> null
    }
}

/** A FILE message's body: the file's name, 1 to 255 characters. */
fun fileBody(fileName: String): String =
    fileName.trim().ifEmpty { DEFAULT_PDF_NAME }.take(MAX_FILE_NAME)

/**
 * A CONTACT message's body, `{"name","phone"}` (name up to 100, phone up to 30 characters, as the
 * backend checks); a contact without a name is sent under its number. Null without a phone number.
 */
fun contactBody(card: ContactCard): String? {
    val phone = card.phone.trim().take(MAX_PHONE)
    if (phone.isEmpty()) return null
    val name = card.name.trim().ifEmpty { phone }.take(MAX_CONTACT_NAME)
    return Json.encodeToString(ContactCard.serializer(), ContactCard(name, phone))
}

/** The card in a CONTACT message's body; null when the body is not one. */
fun parseContact(body: String?): ContactCard? =
    body?.let { runCatching { contactJson.decodeFromString(ContactCard.serializer(), it) }.getOrNull() }
        ?.takeIf { it.phone.isNotBlank() }

/** A LOCATION message's body: "lat,lng" with six decimals each (Ruling 2). */
fun locationBody(lat: Double, lng: Double): String = "${formatCoordinate(lat)},${formatCoordinate(lng)}"

/** The point in a LOCATION message's body, read leniently (spaces, any number of decimals); null when it is none. */
fun parseLocation(body: String?): LatLng? {
    val parts = body?.split(',') ?: return null
    if (parts.size != 2) return null
    val lat = parts[0].trim().toDoubleOrNull() ?: return null
    val lng = parts[1].trim().toDoubleOrNull() ?: return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    return LatLng(lat, lng)
}

/** A recording's or a voice message's length as `m:ss` ("0:07", "4:59", "12:00"). */
fun formatClock(millis: Long): String {
    val seconds = (millis.coerceAtLeast(0) / 1000)
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

private val contactJson =Json { ignoreUnknownKeys = true }

private const val DEFAULT_PDF_NAME = "document.pdf"
private const val MAX_FILE_NAME = 255
private const val MAX_CONTACT_NAME = 100
private const val MAX_PHONE = 30
