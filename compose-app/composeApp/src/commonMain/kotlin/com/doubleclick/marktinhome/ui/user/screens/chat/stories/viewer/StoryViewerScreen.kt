package com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.story.Story
import com.doubleclick.domain.model.story.StoryUser
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.confirm_no
import com.doubleclick.marktinhome.generated.resources.media_close
import com.doubleclick.marktinhome.generated.resources.story_age_hours
import com.doubleclick.marktinhome.generated.resources.story_age_minutes
import com.doubleclick.marktinhome.generated.resources.story_age_now
import com.doubleclick.marktinhome.generated.resources.story_delete
import com.doubleclick.marktinhome.generated.resources.story_delete_confirm
import com.doubleclick.marktinhome.generated.resources.story_delete_message
import com.doubleclick.marktinhome.generated.resources.story_delete_title
import com.doubleclick.marktinhome.generated.resources.story_image
import com.doubleclick.marktinhome.generated.resources.story_next
import com.doubleclick.marktinhome.generated.resources.story_previous
import com.doubleclick.marktinhome.generated.resources.story_unavailable
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * The stories full screen, from [startUserId]'s first one: tap right for the next, left for the
 * previous, hold to pause; my own story can be deleted. It closes after the last story.
 */
class StoryViewerScreen(val startUserId: Long) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<StoryViewerViewModel> { parametersOf(startUserId) }
        val state by viewModel.state.collectAsState()
        var confirmDelete by remember { mutableStateOf(false) }

        StoryResumedEffect(
            onShown = { viewModel.onEvent(StoryViewerEvent.Shown) },
            onHidden = { viewModel.onEvent(StoryViewerEvent.Hidden) }
        )
        LaunchedEffect(state.closed) {
            if (state.closed) navigator.pop()
        }

        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            val user = state.currentUser
            val story = state.currentStory
            when {
                state.error.isNotEmpty() -> ErrorView(
                    message = state.error.getErrorMessage(isError = true),
                    onRetry = { viewModel.onEvent(StoryViewerEvent.Retry) }
                )

                state.isLoading -> LoadingView()

                user == null || story == null -> EmptyView(message = stringResource(Res.string.story_unavailable))

                else -> {
                    StoryPage(user = user, story = story, onEvent = viewModel::onEvent)
                    StoryHeader(
                        user = user,
                        story = story,
                        state = state,
                        onDelete = {
                            viewModel.onEvent(StoryViewerEvent.Pause)
                            confirmDelete = true
                        },
                        onClose = { navigator.pop() }
                    )
                }
            }
            if (user == null || story == null || state.isLoading || state.error.isNotEmpty()) {
                CloseButton(onClick = { navigator.pop() }, modifier = Modifier.align(Alignment.TopEnd))
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(StoryViewerEvent.ClearMessage) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (confirmDelete) {
            DeleteStoryDialog(
                onConfirm = {
                    confirmDelete = false
                    viewModel.onEvent(StoryViewerEvent.Delete)
                    viewModel.onEvent(StoryViewerEvent.Resume)
                },
                onDismiss = {
                    confirmDelete = false
                    viewModel.onEvent(StoryViewerEvent.Resume)
                }
            )
        }
    }
}

/** The picture, and the two tap zones over it: the left third goes back, the rest forward. */
@Composable
private fun StoryPage(user: StoryUser, story: Story, onEvent: (StoryViewerEvent) -> Unit) {
    RemoteImage(
        url = story.imageUrl,
        contentDescription = stringResource(Res.string.story_image, user.user.name),
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
    )
    Row(Modifier.fillMaxSize()) {
        TapZone(
            label = stringResource(Res.string.story_previous),
            onTap = { onEvent(StoryViewerEvent.Previous) },
            onEvent = onEvent,
            modifier = Modifier.weight(1f)
        )
        TapZone(
            label = stringResource(Res.string.story_next),
            onTap = { onEvent(StoryViewerEvent.Next) },
            onEvent = onEvent,
            modifier = Modifier.weight(2f)
        )
    }
}

/** A tap moves on; holding pauses until the finger lifts. */
@Composable
private fun TapZone(
    label: String,
    onTap: () -> Unit,
    onEvent: (StoryViewerEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestTap by rememberUpdatedState(onTap)
    val latestEvent by rememberUpdatedState(onEvent)
    Box(
        modifier
            .fillMaxHeight()
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        latestEvent(StoryViewerEvent.Pause)
                        tryAwaitRelease()
                        latestEvent(StoryViewerEvent.Resume)
                    },
                    // A hold only pauses: letting go after it is not a tap.
                    onLongPress = {},
                    onTap = { latestTap() }
                )
            }
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick(label) {
                    latestTap()
                    true
                }
            }
    )
}

/** One bar per story of the person, the person, the story's age, and Delete (mine) and Close. */
@Composable
private fun StoryHeader(
    user: StoryUser,
    story: Story,
    state: StoryViewerState,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.25f))
            .padding(top = Dimens.spaceSm, start = Dimens.spaceSm, end = Dimens.spaceSm)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            user.stories.forEachIndexed { index, _ ->
                val progress = when {
                    index < state.storyIndex -> 1f
                    index == state.storyIndex -> state.progress
                    else -> 0f
                }
                ProgressSegment(progress, Modifier.weight(1f))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = Dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            Avatar(user.user.imageUrl, user.user.name, size = 36.dp)
            // Name and age take the room left, so the buttons stay at the end.
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
            ) {
                Text(
                    user.user.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                storyAge(story.createdAt)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                }
            }
            if (user.mine) {
                IconButton(onClick = onDelete, enabled = !state.isDeleting) {
                    Icon(AppIcons.Delete, contentDescription = stringResource(Res.string.story_delete), tint = Color.White)
                }
            }
            CloseButton(onClick = onClose)
        }
    }
}

@Composable
private fun ProgressSegment(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.35f))
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(Color.White))
    }
}

@Composable
private fun CloseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(AppIcons.Close, contentDescription = stringResource(Res.string.media_close), tint = Color.White)
    }
}

/** "now", "12m" or "3h" since the story was posted; null when its time is unreadable. */
@Composable
private fun storyAge(createdAt: String): String? {
    val minutes = storyAgeMinutes(createdAt) ?: return null
    return when {
        minutes < 1 -> stringResource(Res.string.story_age_now)
        minutes < 60 -> stringResource(Res.string.story_age_minutes, minutes.toInt())
        else -> stringResource(Res.string.story_age_hours, (minutes / 60).toInt())
    }
}

/** "Delete this story?" before my story is deleted (a Material dialog). */
@Composable
private fun DeleteStoryDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.story_delete_title)) },
        text = { Text(stringResource(Res.string.story_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.story_delete_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.confirm_no)) }
        }
    )
}

/**
 * Shown while the viewer is resumed, Hidden when it is not (another app on top, the screen off) and
 * when it leaves the screen: the story's time only runs while it can be seen.
 */
@Composable
private fun StoryResumedEffect(onShown: () -> Unit, onHidden: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestShown by rememberUpdatedState(onShown)
    val latestHidden by rememberUpdatedState(onHidden)
    DisposableEffect(lifecycleOwner) {
        // Added while already resumed, the observer is sent ON_RESUME at once.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> latestShown()
                Lifecycle.Event.ON_PAUSE -> latestHidden()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            latestHidden()
        }
    }
}
