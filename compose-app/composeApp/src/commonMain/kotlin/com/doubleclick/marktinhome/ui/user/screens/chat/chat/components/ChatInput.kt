package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.media.PickedFile
import com.doubleclick.marktinhome.core.media.rememberVoiceRecorder
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_attach
import com.doubleclick.marktinhome.generated.resources.chat_input_hint
import com.doubleclick.marktinhome.generated.resources.chat_send
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * The attach button, the text box and Send; while the box is empty the mic takes Send's place (hold to
 * record a voice message). [onMessage] gets the recorder's problems as string-resource keys,
 * [onRecordingStarted] is told when a recording starts, and nothing can be sent while not [enabled].
 */
@Composable
fun ChatInput(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onVoice: (PickedFile) -> Unit,
    onMessage: (String) -> Unit,
    onRecordingStarted: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val recorder = rememberVoiceRecorder()
    var recording by remember { mutableStateOf(false) }

    Surface(tonalElevation = 3.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(Dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            if (recording) {
                RecordingBar(recorder, Modifier.weight(1f).heightIn(min = 56.dp).padding(start = Dimens.spaceMd))
            } else {
                IconButton(onClick = onAttach, enabled = enabled) {
                    Icon(AppIcons.Attach, contentDescription = stringResource(Res.string.chat_attach))
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                    placeholder = { Text(stringResource(Res.string.chat_input_hint)) },
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 5
                )
            }
            if (value.isBlank() && enabled) {
                VoiceRecordButton(
                    recorder = recorder,
                    onRecorded = onVoice,
                    onRecordingChange = {
                        recording = it
                        if (it) onRecordingStarted()
                    },
                    onMessage = onMessage
                )
            } else {
                FilledIconButton(onClick = onSend, enabled = enabled) {
                    Icon(AppIcons.Send, contentDescription = stringResource(Res.string.chat_send))
                }
            }
        }
    }
}
