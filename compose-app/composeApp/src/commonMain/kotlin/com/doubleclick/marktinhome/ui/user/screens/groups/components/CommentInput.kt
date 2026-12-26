package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.comment_cancel_reply
import com.doubleclick.marktinhome.generated.resources.comment_hint
import com.doubleclick.marktinhome.generated.resources.comment_reply_hint
import com.doubleclick.marktinhome.generated.resources.comment_replying_to
import com.doubleclick.marktinhome.generated.resources.send_comment
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * The box at the bottom of the post page: while [replyingTo] is set, a bar above it says who is
 * answered (with a button to stop replying); then the text box ([focusRequester] focuses it) and Send,
 * which is enabled by [canSend].
 */
@Composable
fun CommentInput(
    value: String,
    replyingTo: PostComment?,
    canSend: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancelReply: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Surface(tonalElevation = 3.dp, modifier = modifier.fillMaxWidth()) {
        Column {
            HorizontalDivider()
            if (replyingTo != null) {
                Row(
                    Modifier.fillMaxWidth().padding(start = Dimens.spaceMd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
                ) {
                    Icon(AppIcons.Reply, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(Res.string.comment_replying_to, replyingTo.user.name),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            replyingTo.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onCancelReply) {
                        Icon(AppIcons.Close, contentDescription = stringResource(Res.string.comment_cancel_reply))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(Dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    placeholder = {
                        Text(stringResource(if (replyingTo != null) Res.string.comment_reply_hint else Res.string.comment_hint))
                    },
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 5
                )
                FilledIconButton(onClick = onSend, enabled = canSend) {
                    Icon(AppIcons.Send, contentDescription = stringResource(Res.string.send_comment))
                }
            }
        }
    }
}
