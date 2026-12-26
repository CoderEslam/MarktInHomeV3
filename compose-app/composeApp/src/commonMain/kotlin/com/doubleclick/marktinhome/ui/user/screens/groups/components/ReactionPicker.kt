package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.reaction_angry
import com.doubleclick.marktinhome.generated.resources.reaction_angry_emoji
import com.doubleclick.marktinhome.generated.resources.reaction_haha
import com.doubleclick.marktinhome.generated.resources.reaction_haha_emoji
import com.doubleclick.marktinhome.generated.resources.reaction_like
import com.doubleclick.marktinhome.generated.resources.reaction_like_emoji
import com.doubleclick.marktinhome.generated.resources.reaction_love
import com.doubleclick.marktinhome.generated.resources.reaction_love_emoji
import com.doubleclick.marktinhome.generated.resources.reaction_sad
import com.doubleclick.marktinhome.generated.resources.reaction_sad_emoji
import com.doubleclick.marktinhome.generated.resources.reaction_wow
import com.doubleclick.marktinhome.generated.resources.reaction_wow_emoji
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The reaction's name ("Love"). */
val Reaction.label: StringResource
    get() = when (this) {
        Reaction.LIKE -> Res.string.reaction_like
        Reaction.LOVE -> Res.string.reaction_love
        Reaction.HAHA -> Res.string.reaction_haha
        Reaction.WOW -> Res.string.reaction_wow
        Reaction.SAD -> Res.string.reaction_sad
        Reaction.ANGRY -> Res.string.reaction_angry
    }

/** The reaction's face. */
val Reaction.emoji: StringResource
    get() = when (this) {
        Reaction.LIKE -> Res.string.reaction_like_emoji
        Reaction.LOVE -> Res.string.reaction_love_emoji
        Reaction.HAHA -> Res.string.reaction_haha_emoji
        Reaction.WOW -> Res.string.reaction_wow_emoji
        Reaction.SAD -> Res.string.reaction_sad_emoji
        Reaction.ANGRY -> Res.string.reaction_angry_emoji
    }

/**
 * The six reactions in a row (LIKE, LOVE, HAHA, WOW, SAD, ANGRY), opened by a long press on the
 * reaction button; picking one sets it and closes the row.
 */
@Composable
fun ReactionPicker(
    expanded: Boolean,
    selected: Reaction?,
    onPick: (Reaction) -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Row(Modifier.padding(horizontal = Dimens.spaceSm), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            Reaction.entries.forEach { reaction ->
                val name = stringResource(reaction.label)
                IconButton(
                    onClick = { onPick(reaction) },
                    modifier = Modifier.size(44.dp).semantics {
                        contentDescription = name
                        this.selected = reaction == selected
                    }
                ) {
                    Text(stringResource(reaction.emoji), style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}
