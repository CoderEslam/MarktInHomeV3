package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.marktinhome.theme.Dimens

/** Start indent of a reply under its comment (past the comment's avatar). */
private val ReplyIndent = 44.dp

/**
 * A reply, indented under its comment: Like, Reply (the answer goes under the same comment) and
 * Delete in the menu when [PostComment.canDelete], after a confirmation.
 */
@Composable
fun ReplyRow(
    reply: PostComment,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    CommentItem(
        comment = reply,
        avatarSize = 28.dp,
        isReply = true,
        onLike = onLike,
        onReply = onReply,
        onDelete = onDelete,
        modifier = modifier.padding(start = Dimens.screenPadding + ReplyIndent, end = Dimens.screenPadding)
    )
}
