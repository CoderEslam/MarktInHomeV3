package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.data.imageUrl
import com.doubleclick.marktinhome.core.media.PlaybackState
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_pause
import com.doubleclick.marktinhome.generated.resources.chat_play
import com.doubleclick.marktinhome.generated.resources.message_preview_voice
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.formatClock
import org.jetbrains.compose.resources.stringResource

/**
 * A voice message: play/pause, how far it has played and its length (known once it has loaded).
 * [playback] is the chat's one player: only the message it has loaded shows progress.
 * "Uploading…" until it has a URL.
 */
@Composable
fun VoiceBubble(
    url: String?,
    playback: PlaybackState,
    onPlay: (String) -> Unit,
    onPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fullUrl = imageUrl(url)
    if (fullUrl == null) {
        UploadingLabel(modifier)
        return
    }
    val current = playback.isOf(fullUrl)
    val playing = current && playback.isPlaying
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        FilledTonalIconButton(onClick = { if (playing) onPause() else onPlay(fullUrl) }) {
            Icon(
                if (playing) AppIcons.Pause else AppIcons.Play,
                contentDescription = stringResource(if (playing) Res.string.chat_pause else Res.string.chat_play)
            )
        }
        Column(Modifier.width(160.dp), verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            val progress = if (current && playback.durationMs > 0) {
                (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(
                progress = { progress },
                color = LocalContentColor.current,
                trackColor = LocalContentColor.current.copy(alpha = 0.2f)
            )
            Text(
                when {
                    current && playback.durationMs > 0 ->
                        "${formatClock(playback.positionMs)} / ${formatClock(playback.durationMs)}"
                    else -> stringResource(Res.string.message_preview_voice)
                },
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
