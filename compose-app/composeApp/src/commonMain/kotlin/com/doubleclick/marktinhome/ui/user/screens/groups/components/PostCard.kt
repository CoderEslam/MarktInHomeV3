package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.confirm_no
import com.doubleclick.marktinhome.generated.resources.post_comment
import com.doubleclick.marktinhome.generated.resources.post_comments_count
import com.doubleclick.marktinhome.generated.resources.post_delete
import com.doubleclick.marktinhome.generated.resources.post_delete_message
import com.doubleclick.marktinhome.generated.resources.post_delete_title
import com.doubleclick.marktinhome.generated.resources.post_edit
import com.doubleclick.marktinhome.generated.resources.post_date_edited
import com.doubleclick.marktinhome.generated.resources.post_options
import com.doubleclick.marktinhome.generated.resources.post_see_more
import com.doubleclick.marktinhome.generated.resources.post_share
import com.doubleclick.marktinhome.shareText
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Lines of a post's text shown before "See more". */
private const val COLLAPSED_LINES = 6

/**
 * One post in a group's feed (and at the top of its own page): the author, the date ("Edited" when it
 * was), the text (collapsed after [COLLAPSED_LINES] lines with "See more"), the media, then the reaction
 * button, "N comments" ([onOpenComments]) and Share. The menu offers Edit when [Post.canEdit] and
 * Delete when [Post.canDelete], Delete after a confirmation. With [enabled] false (the skeleton's
 * stand-ins) nothing reacts to a tap. A video shows its first frame only with [videoFrame] (the post
 * page): in the feed a placeholder stands in, so no video is downloaded to draw a frame.
 */
@Composable
fun PostCard(
    post: Post,
    onToggleLike: () -> Unit,
    onReact: (Reaction) -> Unit,
    onOpenComments: () -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    videoFrame: Boolean = false
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(vertical = Dimens.spaceSm)) {
        PostAuthor(post, enabled, onEdit, onDelete = { confirmDelete = true })
        post.body?.takeIf { it.isNotBlank() }?.let { body ->
            PostBody(body, Modifier.padding(horizontal = Dimens.screenPadding, vertical = Dimens.spaceXs))
        }
        if (post.media.isNotEmpty()) {
            PostMediaView(
                post.media,
                onOpenImage = onOpenImage,
                onOpenVideo = onOpenVideo,
                enabled = enabled,
                videoFrame = videoFrame,
                modifier = Modifier.padding(top = Dimens.spaceSm)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ReactionButton(
                myReaction = post.myReaction,
                count = post.reactionCount,
                onToggle = onToggleLike,
                onReact = onReact,
                enabled = enabled
            )
            TextButton(onClick = onOpenComments, enabled = enabled) {
                Icon(AppIcons.Comment, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    if (post.commentCount > 0) pluralStringResource(Res.plurals.post_comments_count, post.commentCount, post.commentCount)
                    else stringResource(Res.string.post_comment),
                    modifier = Modifier.padding(start = Dimens.spaceXs)
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { shareText(post.shareUrl) }, enabled = enabled && post.shareUrl.isNotEmpty()) {
                Icon(AppIcons.Share, contentDescription = stringResource(Res.string.post_share))
            }
        }
        HorizontalDivider()
    }
    if (confirmDelete) {
        DeletePostDialog(
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun PostAuthor(post: Post, enabled: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = Dimens.screenPadding, end = Dimens.spaceXs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        Avatar(imageUrl = post.author.imageUrl, name = post.author.name, size = 40.dp)
        Column(Modifier.weight(1f)) {
            Text(
                post.author.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val date = formatLocalDateTime(post.createdAt)
            Text(
                if (post.edited) stringResource(Res.string.post_date_edited, date) else date,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (post.canEdit || post.canDelete) {
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                    Icon(AppIcons.More, contentDescription = stringResource(Res.string.post_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (post.canEdit) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.post_edit)) },
                            leadingIcon = { Icon(AppIcons.Edit, contentDescription = null) },
                            onClick = { menuOpen = false; onEdit() }
                        )
                    }
                    if (post.canDelete) {
                        DropdownMenuItem(
                            text = { Text(stringResource(Res.string.post_delete)) },
                            leadingIcon = { Icon(AppIcons.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
            }
        }
    }
}

/** The text, cut after [COLLAPSED_LINES] lines with "See more" when it is longer. */
@Composable
private fun PostBody(body: String, modifier: Modifier = Modifier) {
    var expanded by remember(body) { mutableStateOf(false) }
    var cut by remember(body) { mutableStateOf(false) }
    Column(modifier) {
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (expanded) Int.MAX_VALUE else COLLAPSED_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) cut = it.hasVisualOverflow }
        )
        if (cut && !expanded) {
            TextButton(onClick = { expanded = true }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(Res.string.post_see_more))
            }
        }
    }
}

/** "Delete this post?" before the post is deleted for everyone (a Material dialog). */
@Composable
private fun DeletePostDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.post_delete_title)) },
        text = { Text(stringResource(Res.string.post_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.post_delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.confirm_no)) }
        }
    )
}
