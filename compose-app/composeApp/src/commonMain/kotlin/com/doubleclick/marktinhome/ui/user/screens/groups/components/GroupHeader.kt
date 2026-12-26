package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.Group
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.group_cover
import com.doubleclick.marktinhome.generated.resources.group_created_by
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.stringResource

private val CoverHeight = 160.dp
private val PhotoSize = 88.dp

/**
 * The top of a group's page: the cover as the background, the round group photo over its lower
 * edge, the name, the details, and "Created by {owner} · {date}". Tapping the owner's name opens
 * the chat with them ([onOpenOwner]); on my own group the name is plain text.
 */
@Composable
fun GroupHeader(
    group: Group,
    onOpenOwner: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(CoverHeight + PhotoSize / 2)) {
            RemoteImage(
                url = group.coverUrl,
                contentDescription = stringResource(Res.string.group_cover),
                modifier = Modifier.fillMaxWidth().height(CoverHeight)
            )
            Avatar(
                imageUrl = group.imageUrl,
                name = group.name,
                size = PhotoSize,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = Dimens.screenPadding)
                    .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
        Column(
            Modifier.padding(horizontal = Dimens.screenPadding, vertical = Dimens.spaceMd),
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            Text(group.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            group.details?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge)
            }
            CreatedBy(group, onOpenOwner)
        }
    }
}

@Composable
private fun CreatedBy(group: Group, onOpenOwner: (Long) -> Unit) {
    val owner = group.owner
    val line = stringResource(Res.string.group_created_by, owner.name, formatLocalDateTime(group.createdAt))
    val linkColor = MaterialTheme.colorScheme.primary
    // The owner's name is a link to the chat with them, unless the owner is me.
    val tappable = !group.isOwner && owner.id > 0 && owner.name.isNotEmpty()
    val text = buildAnnotatedString {
        append(line)
        val start = line.indexOf(owner.name)
        if (tappable && start >= 0) {
            addLink(
                LinkAnnotation.Clickable(
                    tag = "owner",
                    styles = TextLinkStyles(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold))
                ) { onOpenOwner(owner.id) },
                start,
                start + owner.name.length
            )
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
