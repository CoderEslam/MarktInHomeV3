package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.media.AppPermission
import com.doubleclick.marktinhome.core.media.MAX_VOICE_DURATION
import com.doubleclick.marktinhome.core.media.PickedFile
import com.doubleclick.marktinhome.core.media.VoiceRecorder
import com.doubleclick.marktinhome.core.media.hasPermission
import com.doubleclick.marktinhome.core.media.rememberPermissionRequest
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_mic_continue
import com.doubleclick.marktinhome.generated.resources.chat_mic_denied
import com.doubleclick.marktinhome.generated.resources.chat_mic_rationale
import com.doubleclick.marktinhome.generated.resources.chat_mic_title
import com.doubleclick.marktinhome.generated.resources.chat_record_voice
import com.doubleclick.marktinhome.generated.resources.chat_slide_to_cancel
import com.doubleclick.marktinhome.generated.resources.confirm_no
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.formatClock
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/** How far left the finger must slide to throw the recording away. */
private val CancelSlide = 96.dp

/**
 * The mic in place of Send while the input is empty: hold to record, release to send, slide left to
 * throw it away; a recording that reaches [MAX_VOICE_DURATION] is sent by itself. The first press asks
 * for the microphone (after saying why). [onRecordingChange] tells when a recording starts and ends;
 * problems go to [onMessage] as string-resource keys.
 */
@Composable
fun VoiceRecordButton(
    recorder: VoiceRecorder,
    onRecorded: (PickedFile) -> Unit,
    onRecordingChange: (Boolean) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var recording by remember { mutableStateOf(false) }
    var explaining by remember { mutableStateOf(false) }
    val latestRecorded by rememberUpdatedState(onRecorded)
    val latestRecordingChange by rememberUpdatedState(onRecordingChange)
    val latestMessage by rememberUpdatedState(onMessage)
    val askMic = rememberPermissionRequest(AppPermission.MICROPHONE) { granted ->
        if (!granted) latestMessage("chat_mic_denied")
    }
    val cancelSlidePx = with(LocalDensity.current) { CancelSlide.toPx() }

    // Each ends the recording once: a release after the time limit sent it changes nothing.
    fun begin() {
        if (!recorder.start()) {
            latestMessage("chat_mic_unavailable")
            return
        }
        recording = true
        latestRecordingChange(true)
    }

    fun finish() {
        if (!recording) return
        recording = false
        latestRecordingChange(false)
        val file = recorder.stop()
        if (file != null) latestRecorded(file) else latestMessage("chat_voice_hold")
    }

    fun abort() {
        if (!recording) return
        recording = false
        latestRecordingChange(false)
        recorder.cancel()
    }

    LaunchedEffect(recording) {
        if (recording) {
            recorder.elapsed.first { it >= MAX_VOICE_DURATION }
            finish()
        }
    }

    val label = stringResource(Res.string.chat_record_voice)
    Box(
        modifier
            .size(48.dp)
            .background(
                if (recording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                CircleShape
            )
            .semantics {
                contentDescription = label
                role = Role.Button
            }
            .pointerInput(recorder) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!hasPermission(AppPermission.MICROPHONE)) {
                        explaining = true
                        return@awaitEachGesture
                    }
                    begin()
                    if (!recording) return@awaitEachGesture
                    down.consume()
                    var released = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (change.position.x - down.position.x < -cancelSlidePx) break
                            if (!change.pressed) {
                                released = true
                                break
                            }
                            change.consume()
                        }
                    } finally {
                        // Released: send. Slid away, or the gesture was cut off (the app left the screen): throw away.
                        if (released) finish() else abort()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            AppIcons.Mic,
            contentDescription = null,
            tint = if (recording) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
        )
    }

    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            title = { Text(stringResource(Res.string.chat_mic_title)) },
            text = { Text(stringResource(Res.string.chat_mic_rationale)) },
            confirmButton = {
                TextButton(onClick = {
                    explaining = false
                    askMic.launch()
                }) { Text(stringResource(Res.string.chat_mic_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { explaining = false }) { Text(stringResource(Res.string.confirm_no)) }
            }
        )
    }
}

/** In place of the text box while recording: a red dot, the time so far and how to cancel. */
@Composable
fun RecordingBar(recorder: VoiceRecorder, modifier: Modifier = Modifier) {
    val elapsed by recorder.elapsed.collectAsState()
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        Text(formatClock(elapsed.inWholeMilliseconds), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(Res.string.chat_slide_to_cancel),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
