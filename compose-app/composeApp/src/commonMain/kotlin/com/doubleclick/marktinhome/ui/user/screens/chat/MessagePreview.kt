package com.doubleclick.marktinhome.ui.user.screens.chat

import androidx.compose.runtime.Composable
import com.doubleclick.data.json
import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageReply
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.message_preview_deleted
import com.doubleclick.marktinhome.generated.resources.message_preview_location
import com.doubleclick.marktinhome.generated.resources.message_preview_photo
import com.doubleclick.marktinhome.generated.resources.message_preview_unknown
import com.doubleclick.marktinhome.generated.resources.message_preview_video
import com.doubleclick.marktinhome.generated.resources.message_preview_voice
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * One line for a message, as the backend writes it for a reply: the text, "Photo", "Video",
 * "Voice message", the file name, the contact's name, "Location", or "This message was deleted".
 */
@Composable
fun Message.previewText(): String {
    if (deleted) return stringResource(Res.string.message_preview_deleted)
    return when (type) {
        MessageType.TEXT -> body.orEmpty()
        MessageType.IMAGE -> stringResource(Res.string.message_preview_photo)
        MessageType.VIDEO -> stringResource(Res.string.message_preview_video)
        MessageType.VOICE -> stringResource(Res.string.message_preview_voice)
        MessageType.FILE -> body?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.message_preview_unknown)
        MessageType.CONTACT -> contactName() ?: stringResource(Res.string.message_preview_unknown)
        MessageType.LOCATION -> stringResource(Res.string.message_preview_location)
        MessageType.UNKNOWN -> stringResource(Res.string.message_preview_unknown)
    }
}

/** The quoted line of a reply: the backend's preview, or the same text made from its type. */
@Composable
fun MessageReply.previewText(): String {
    if (deleted) return stringResource(Res.string.message_preview_deleted)
    return preview?.takeIf { it.isNotBlank() } ?: Message(type = type).previewText()
}

/** The name on a CONTACT message's card; null when the body is not a card. */
private fun Message.contactName(): String? =
    body?.let { runCatching { json().decodeFromString<ContactCard>(it) }.getOrNull() }
        ?.name?.takeIf { it.isNotBlank() }

/**
 * A message time (the backend's `yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`, UTC) in the device's local time:
 * `HH:mm` today, `yyyy-MM-dd` before. Text that is not a date is shown as it is.
 */
fun formatChatTime(
    iso: String,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZoneContext.System.currentTimeZone()
): String =
    try {
        val local = Instant.parse(iso).toLocalDateTime(zone)
        if (local.date == now.toLocalDateTime(zone).date) {
            "${local.hour.pad(2)}:${local.minute.pad(2)}"
        } else {
            "${local.year.pad(4)}-${(local.month.ordinal + 1).pad(2)}-${local.day.pad(2)}"
        }
    } catch (_: IllegalArgumentException) {
        iso
    }

private fun Int.pad(length: Int) = toString().padStart(length, '0')

/** A bubble's time: always `HH:mm` in the device's local time (the date divider above carries the day). */
fun formatBubbleTime(iso: String, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    try {
        val local = Instant.parse(iso).toLocalDateTime(zone)
        "${local.hour.pad(2)}:${local.minute.pad(2)}"
    } catch (_: IllegalArgumentException) {
        iso
    }

/** The peer's "last seen": `HH:mm` today, `yyyy-MM-dd HH:mm` before, in the device's local time. */
fun formatLastSeen(
    iso: String,
    now: Instant = Clock.System.now(),
    zone: TimeZone = TimeZoneContext.System.currentTimeZone()
): String =
    try {
        if (Instant.parse(iso).toLocalDateTime(zone).date == now.toLocalDateTime(zone).date) formatBubbleTime(iso, zone)
        else formatLocalDateTime(iso, zone)
    } catch (_: IllegalArgumentException) {
        iso
    }
