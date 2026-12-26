package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.post_choose_reaction
import com.doubleclick.marktinhome.generated.resources.post_more_reactions
import com.doubleclick.marktinhome.generated.resources.reaction_like
import com.doubleclick.marktinhome.generated.resources.reaction_state
import com.doubleclick.marktinhome.generated.resources.reaction_state_none
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import dev.glint.compose.interaction.pop
import org.jetbrains.compose.resources.stringResource

/**
 * A post's reaction button with the count: my reaction's face and name (or "Like" when I have none).
 * A tap toggles LIKE ([onToggle]); a long press, or the small chevron next to it, opens
 * [ReactionPicker] ([onReact]). It pops (Glint) when my reaction is set.
 */
@Composable
fun ReactionButton(
    myReaction: Reaction?,
    count: Int,
    onToggle: () -> Unit,
    onReact: (Reaction) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var picking by remember { mutableStateOf(false) }
    val color = if (myReaction != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val state = if (myReaction != null) {
        stringResource(Res.string.reaction_state, stringResource(myReaction.label))
    } else {
        stringResource(Res.string.reaction_state_none)
    }
    Box(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    // The pop burst draws outside the button: it sits ahead of the clip.
                    .pop(myReaction != null)
                    .clip(RoundedCornerShape(Dimens.spaceSm))
                    .combinedClickable(
                        enabled = enabled,
                        role = Role.Button,
                        onLongClickLabel = stringResource(Res.string.post_choose_reaction),
                        onLongClick = { picking = true },
                        onClick = onToggle
                    )
                    .semantics { stateDescription = state }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = Dimens.spaceSm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceXs)
            ) {
                if (myReaction == null) {
                    Icon(AppIcons.Like, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                } else {
                    Text(stringResource(myReaction.emoji), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    stringResource(myReaction?.label ?: Res.string.reaction_like),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (myReaction != null) FontWeight.SemiBold else null,
                    color = color
                )
                if (count > 0) {
                    Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            // The picker without a long press: a visible target of its own.
            IconButton(onClick = { picking = true }, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(
                    AppIcons.MoreReactions,
                    contentDescription = stringResource(Res.string.post_more_reactions),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        ReactionPicker(
            expanded = picking,
            selected = myReaction,
            onPick = { reaction ->
                picking = false
                onReact(reaction)
            },
            onDismiss = { picking = false }
        )
    }
}
