package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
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
 * the chat with them ([onOpenOwner]) through a 48dp target; on my own group, or with no name, it is
 * plain text.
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreatedBy(group: Group, onOpenOwner: (Long) -> Unit) {
    val owner = group.owner
    val date = formatLocalDateTime(group.createdAt)
    // Split the template around the owner's argument (never by searching the formatted text, which
    // would find a name such as "by" inside "Created by"), whatever order a translation puts them in.
    val template = stringResource(Res.string.group_created_by)
    val prefix = template.substringBefore(OWNER_ARG).replace(DATE_ARG, date)
    val suffix = template.substringAfter(OWNER_ARG, missingDelimiterValue = "").replace(DATE_ARG, date)
    // The owner's name opens the chat with them, unless the owner is me (or has no name to tap).
    val tappable = !group.isOwner && owner.id > 0 && owner.name.isNotBlank()
    val style = MaterialTheme.typography.bodyMedium
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(verticalArrangement = Arrangement.Center) {
        Text(prefix, style = style, color = color, modifier = Modifier.align(Alignment.CenterVertically))
        Text(
            owner.name,
            style = style,
            color = if (tappable) MaterialTheme.colorScheme.primary else color,
            fontWeight = if (tappable) FontWeight.SemiBold else null,
            modifier = if (tappable) {
                // A 48dp target, the name centered in it.
                Modifier
                    .align(Alignment.CenterVertically)
                    .clickable(role = Role.Button, onClick = { onOpenOwner(owner.id) })
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(Alignment.CenterVertically)
            } else Modifier.align(Alignment.CenterVertically)
        )
        Text(suffix, style = style, color = color, modifier = Modifier.align(Alignment.CenterVertically))
    }
}

private const val OWNER_ARG = "%1${'$'}s"
private const val DATE_ARG = "%2${'$'}s"
