package com.doubleclick.marktinhome.ui.user.screens.chat.stories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.stories_add
import com.doubleclick.marktinhome.generated.resources.stories_posting
import com.doubleclick.marktinhome.generated.resources.stories_view
import com.doubleclick.marktinhome.generated.resources.stories_view_mine
import com.doubleclick.marktinhome.generated.resources.stories_your_story
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.stringResource

private val StoryAvatarSize = 60.dp
private val RingWidth = 2.dp
private val RingGap = 3.dp
private val ItemWidth = 72.dp

/**
 * "Your story" first (add one with [onAdd], or open mine), then everyone else with a live story;
 * [onOpen] gets the person's id. Disabled while [enabled] is false (the list's skeleton).
 */
@Composable
fun StoriesRow(
    state: StoriesRowState,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Dimens.screenPadding, vertical = Dimens.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        item(key = "mine") {
            MyStoryItem(state = state, onAdd = onAdd, onOpen = { onOpen(state.me.id) }, enabled = enabled)
        }
        items(state.others, key = { it.user.id }) { storyUser ->
            StoryItem(
                label = stringResource(Res.string.stories_view, storyUser.user.name),
                name = storyUser.user.name,
                onClick = { onOpen(storyUser.user.id) },
                enabled = enabled
            ) {
                StoryRing { Avatar(storyUser.user.imageUrl, storyUser.user.name, size = StoryAvatarSize) }
            }
        }
    }
}

/**
 * Without a story: my avatar with a "+" badge, and a tap adds one. With one: my newest story in its
 * ring, a tap opens it, and the badge (also an accessibility action) adds another. While a story
 * posts, a progress ring turns around it and adding waits.
 */
@Composable
private fun MyStoryItem(state: StoriesRowState, onAdd: () -> Unit, onOpen: () -> Unit, enabled: Boolean) {
    val hasStory = state.myStories.isNotEmpty()
    val canAdd = enabled && !state.isUploading
    val addLabel = stringResource(Res.string.stories_add)
    val label = when {
        state.isUploading -> stringResource(Res.string.stories_posting)
        hasStory -> stringResource(Res.string.stories_view_mine)
        else -> addLabel
    }
    StoryItem(
        label = label,
        name = stringResource(Res.string.stories_your_story),
        onClick = if (hasStory) onOpen else onAdd,
        enabled = if (hasStory) enabled else canAdd,
        modifier = Modifier.semantics {
            if (hasStory && canAdd) customActions = listOf(CustomAccessibilityAction(addLabel) { onAdd(); true })
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (hasStory) {
                StoryRing {
                    RemoteImage(state.myStories.last().imageUrl, Modifier.size(StoryAvatarSize).clip(CircleShape))
                }
            } else {
                Box(Modifier.padding(RingWidth + RingGap)) {
                    Avatar(state.me.imageUrl, state.me.name, size = StoryAvatarSize)
                }
            }
            if (state.isUploading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(StoryAvatarSize + (RingWidth + RingGap) * 2),
                    strokeWidth = RingWidth + 1.dp
                )
            }
            AddBadge(
                onClick = onAdd,
                enabled = canAdd,
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }
    }
}

/** One person: the round picture over the name; the whole item is one button for [label]. */
@Composable
private fun StoryItem(
    label: String,
    name: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit
) {
    Column(
        modifier
            .width(ItemWidth)
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)
    ) {
        // Read as the label only, not the avatar's letter and the name.
        Column(
            Modifier.clearAndSetSemantics { contentDescription = label },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)
        ) {
            picture()
            Text(
                name,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** The coloured ring of a person with a live story. */
@Composable
private fun StoryRing(content: @Composable () -> Unit) {
    Box(
        Modifier
            .border(RingWidth, MaterialTheme.colorScheme.primary, CircleShape)
            .padding(RingWidth + RingGap),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** The small "+" on my picture; read through its parent (or its custom action), not on its own. */
@Composable
private fun AddBadge(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            AppIcons.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size - 8.dp)
        )
    }
}
