package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.comment_delete
import com.doubleclick.marktinhome.generated.resources.comment_delete_message
import com.doubleclick.marktinhome.generated.resources.comment_delete_reply_title
import com.doubleclick.marktinhome.generated.resources.comment_delete_title
import com.doubleclick.marktinhome.generated.resources.comment_hide_replies
import com.doubleclick.marktinhome.generated.resources.comment_like
import com.doubleclick.marktinhome.generated.resources.comment_options
import com.doubleclick.marktinhome.generated.resources.comment_reply
import com.doubleclick.marktinhome.generated.resources.comment_liked
import com.doubleclick.marktinhome.generated.resources.comment_like_count
import com.doubleclick.marktinhome.generated.resources.comment_like_description
import com.doubleclick.marktinhome.generated.resources.comment_view_replies
import com.doubleclick.marktinhome.generated.resources.confirm_no
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A top-level comment on the post page: the avatar, the name and date, the text, then Like with its
 * count, Reply, and "View N replies" / "Hide replies" when it has replies ([repliesShown]: they are
 * open under it). The menu offers Delete when [PostComment.canDelete], after a confirmation.
 */
@Composable
fun CommentRow(
    comment: PostComment,
    repliesShown: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onToggleReplies: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    CommentItem(
        comment = comment,
        avatarSize = 36.dp,
        isReply = false,
        onLike = onLike,
        onReply = onReply,
        onDelete = onDelete,
        modifier = modifier.padding(horizontal = Dimens.screenPadding)
    ) {
        if (comment.replyCount > 0) {
            TextButton(onClick = onToggleReplies, contentPadding = ActionPadding) {
                Text(
                    if (repliesShown) stringResource(Res.string.comment_hide_replies)
                    else pluralStringResource(Res.plurals.comment_view_replies, comment.replyCount, comment.replyCount),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/** What a comment and a reply share; [extraActions] follow Like and Reply. */
@Composable
internal fun CommentItem(
    comment: PostComment,
    avatarSize: Dp,
    isReply: Boolean,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    extraActions: @Composable () -> Unit = {}
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        Avatar(
            imageUrl = comment.user.imageUrl,
            name = comment.user.name,
            size = avatarSize,
            modifier = Modifier.padding(top = Dimens.spaceSm)
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .padding(top = Dimens.spaceSm)
                ) {
                    Text(
                        comment.user.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        formatLocalDateTime(comment.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (comment.canDelete) CommentMenu(onDelete = { confirmDelete = true })
            }
            Text(comment.body, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Dimens.spaceXs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                LikeButton(liked = comment.likedByMe, count = comment.likeCount, onClick = onLike)
                TextButton(onClick = onReply, contentPadding = ActionPadding) {
                    Text(stringResource(Res.string.comment_reply), style = MaterialTheme.typography.labelLarge)
                }
                extraActions()
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = {
                Text(stringResource(if (isReply) Res.string.comment_delete_reply_title else Res.string.comment_delete_title))
            },
            text = { Text(stringResource(Res.string.comment_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text(stringResource(Res.string.comment_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(Res.string.confirm_no)) }
            }
        )
    }
}

/** Like with its count, in the accent color while I like it ("Liked" to a screen reader). */
@Composable
private fun LikeButton(liked: Boolean, count: Int, onClick: () -> Unit) {
    val color = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val description = if (count > 0) pluralStringResource(Res.plurals.comment_like_description, count, count)
    else stringResource(Res.string.comment_like)
    val likedState = stringResource(Res.string.comment_liked)
    TextButton(
        onClick = onClick,
        contentPadding = ActionPadding,
        modifier = Modifier.semantics {
            contentDescription = description
            if (liked) stateDescription = likedState
        }
    ) {
        Icon(AppIcons.Like, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            if (count > 0) pluralStringResource(Res.plurals.comment_like_count, count, count) else stringResource(Res.string.comment_like),
            color = color,
            style = MaterialTheme.typography.labelLarge,
            // The button's description already says it, with the count.
            modifier = Modifier.padding(start = Dimens.spaceXs).clearAndSetSemantics {}
        )
    }
}

@Composable
private fun CommentMenu(onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(AppIcons.More, contentDescription = stringResource(Res.string.comment_options))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.comment_delete)) },
                leadingIcon = { Icon(AppIcons.Delete, contentDescription = null) },
                onClick = { menuOpen = false; onDelete() }
            )
        }
    }
}

private val ActionPadding = PaddingValues(horizontal = Dimens.spaceSm)
