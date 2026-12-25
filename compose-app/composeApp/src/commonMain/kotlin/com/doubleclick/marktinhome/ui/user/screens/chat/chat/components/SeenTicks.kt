package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_message_failed
import com.doubleclick.marktinhome.generated.resources.chat_message_seen
import com.doubleclick.marktinhome.generated.resources.chat_message_sending
import com.doubleclick.marktinhome.generated.resources.chat_message_sent
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.SendState
import org.jetbrains.compose.resources.stringResource

private val TickSize = 14.dp

/**
 * Where my message is: a clock while sending, an alert when it failed, one tick when the server has it
 * and two once the peer has read it ([seen]).
 */
@Composable
fun SeenTicks(sendState: SendState, seen: Boolean, modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
    val color = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else tint
    when (sendState) {
        SendState.SENDING -> Icon(
            AppIcons.Sending,
            contentDescription = stringResource(Res.string.chat_message_sending),
            tint = color,
            modifier = modifier.size(TickSize)
        )
        SendState.FAILED -> Icon(
            AppIcons.NotSent,
            contentDescription = stringResource(Res.string.chat_message_failed),
            tint = MaterialTheme.colorScheme.error,
            modifier = modifier.size(TickSize)
        )
        SendState.SENT -> if (seen) {
            val description = stringResource(Res.string.chat_message_seen)
            // Feather has no double tick: two ticks, the second a little to the right.
            Box(modifier.width(TickSize + 5.dp).clearAndSetSemantics { contentDescription = description }) {
                Icon(AppIcons.Check, contentDescription = null, tint = color, modifier = Modifier.size(TickSize))
                Icon(
                    AppIcons.Check,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(TickSize).offset(x = 5.dp)
                )
            }
        } else {
            Icon(
                AppIcons.Check,
                contentDescription = stringResource(Res.string.chat_message_sent),
                tint = color,
                modifier = modifier.size(TickSize)
            )
        }
    }
}
