package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.media.PlaybackState
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_copy
import com.doubleclick.marktinhome.generated.resources.chat_delete
import com.doubleclick.marktinhome.generated.resources.chat_message_options
import com.doubleclick.marktinhome.generated.resources.chat_open_file
import com.doubleclick.marktinhome.generated.resources.chat_open_location
import com.doubleclick.marktinhome.generated.resources.chat_open_photo
import com.doubleclick.marktinhome.generated.resources.chat_play_video
import com.doubleclick.marktinhome.generated.resources.chat_reply
import com.doubleclick.marktinhome.generated.resources.chat_retry_send
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.ChatMessageUi
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.SendState
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.parseContact
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.parseLocation
import com.doubleclick.marktinhome.ui.user.screens.chat.formatBubbleTime
import com.doubleclick.marktinhome.ui.user.screens.chat.previewText
import org.jetbrains.compose.resources.stringResource

/**
 * One message: mine on the right in the accent color, the peer's on the left. A long press offers
 * Reply and Copy, and Delete on my own; a failed one has "Send again" under it.
 * [quotedAuthor] is the name over a reply's quote ("You" or the peer). A photo, video, PDF or location
 * opens with a tap ([onOpen]); a voice message plays in [playback], the chat's one player.
 */
@Composable
fun MessageBubble(
    item: ChatMessageUi,
    isMine: Boolean,
    seen: Boolean,
    quotedAuthor: String,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit,
    playback: PlaybackState,
    onPlayVoice: (String) -> Unit,
    onPauseVoice: () -> Unit,
    onOpen: (Message) -> Unit,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val message = item.message
    // Only a message the server has, and not deleted, can be answered, copied or deleted.
    val hasMenu = item.sendState == SendState.SENT && !message.deleted
    val canCopy = message.type == MessageType.TEXT && !message.body.isNullOrEmpty()
    val openLabel = openLabel(message)
    var menuOpen by remember { mutableStateOf(false) }
    val container = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val content = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier.fillMaxWidth().padding(horizontal = Dimens.spaceMd, vertical = 2.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box {
            Surface(
                color = container,
                contentColor = content,
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isMine) 16.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 16.dp
                ),
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .combinedClickable(
                        enabled = hasMenu,
                        onLongClickLabel = stringResource(Res.string.chat_message_options),
                        onLongClick = { menuOpen = true },
                        onClickLabel = openLabel,
                        onClick = { if (openLabel != null) onOpen(message) }
                    )
            ) {
                Column(
                    Modifier.padding(horizontal = Dimens.spaceMd, vertical = Dimens.spaceSm),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)
                ) {
                    // A deleted message keeps nothing of what it said, its quote included.
                    message.replyTo?.takeIf { !message.deleted }?.let { reply ->
                        QuotedReply(authorName = quotedAuthor, preview = reply.previewText())
                    }
                    MessageContent(message, playback, onPlayVoice, onPauseVoice, onCall)
                    Row(
                        Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceXs)
                    ) {
                        Text(
                            formatBubbleTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = content.copy(alpha = 0.7f)
                        )
                        if (isMine) SeenTicks(item.sendState, seen, tint = content.copy(alpha = 0.7f))
                    }
                }
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.chat_reply)) },
                    leadingIcon = { Icon(AppIcons.Reply, contentDescription = null) },
                    onClick = { menuOpen = false; onReply() }
                )
                if (canCopy) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.chat_copy)) },
                        leadingIcon = { Icon(AppIcons.Copy, contentDescription = null) },
                        onClick = { menuOpen = false; onCopy() }
                    )
                }
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.chat_delete)) },
                        leadingIcon = { Icon(AppIcons.Delete, contentDescription = null) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
        if (item.sendState == SendState.FAILED) {
            TextButton(onClick = onRetry) {
                Icon(AppIcons.Resend, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(stringResource(Res.string.chat_retry_send), modifier = Modifier.padding(start = Dimens.spaceXs))
            }
        }
    }
}

/** What the message shows: the text, or its photo, video, voice, PDF, contact or location. */
@Composable
private fun MessageContent(
    message: Message,
    playback: PlaybackState,
    onPlayVoice: (String) -> Unit,
    onPauseVoice: () -> Unit,
    onCall: (String) -> Unit
) {
    if (!message.deleted) {
        when (message.type) {
            MessageType.IMAGE -> return ImageBubble(message.mediaUrl)
            MessageType.VIDEO -> return VideoBubble(message.mediaUrl)
            MessageType.VOICE -> return VoiceBubble(message.mediaUrl, playback, onPlayVoice, onPauseVoice)
            MessageType.FILE -> return FileBubble(message.previewText(), uploading = message.mediaUrl == null)
            MessageType.CONTACT -> parseContact(message.body)?.let { return ContactBubble(it, onCall) }
            MessageType.LOCATION -> parseLocation(message.body)?.let { return LocationBubble(it) }
            else -> Unit
        }
    }
    Text(
        message.previewText(),
        style = MaterialTheme.typography.bodyLarge,
        fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal
    )
}

/** What a tap on the bubble does, said for accessibility; null when a tap does nothing. */
@Composable
private fun openLabel(message: Message): String? {
    if (message.deleted) return null
    return when (message.type) {
        MessageType.IMAGE -> message.mediaUrl?.let { stringResource(Res.string.chat_open_photo) }
        MessageType.VIDEO -> message.mediaUrl?.let { stringResource(Res.string.chat_play_video) }
        MessageType.FILE -> message.mediaUrl?.let { stringResource(Res.string.chat_open_file, message.previewText()) }
        MessageType.LOCATION -> parseLocation(message.body)?.let { stringResource(Res.string.chat_open_location) }
        else -> null
    }
}
