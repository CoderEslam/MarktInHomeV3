package com.doubleclick.marktinhome.ui.user.screens.groups.post

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import com.doubleclick.data.json
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.image.rememberImagesPicker
import com.doubleclick.marktinhome.core.media.rememberVideoPicker
import com.doubleclick.marktinhome.core.navigation.SystemBackHandler
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.message_preview_photo
import com.doubleclick.marktinhome.generated.resources.message_preview_video
import com.doubleclick.marktinhome.generated.resources.post_add_photos
import com.doubleclick.marktinhome.generated.resources.post_add_video
import com.doubleclick.marktinhome.generated.resources.post_body_hint
import com.doubleclick.marktinhome.generated.resources.post_discard
import com.doubleclick.marktinhome.generated.resources.post_discard_message
import com.doubleclick.marktinhome.generated.resources.post_discard_title
import com.doubleclick.marktinhome.generated.resources.post_editor_edit_title
import com.doubleclick.marktinhome.generated.resources.post_editor_new_title
import com.doubleclick.marktinhome.generated.resources.post_keep_editing
import com.doubleclick.marktinhome.generated.resources.post_posting
import com.doubleclick.marktinhome.generated.resources.post_publish
import com.doubleclick.marktinhome.generated.resources.post_remove_media
import com.doubleclick.marktinhome.generated.resources.post_unknown_dropped
import com.doubleclick.marktinhome.generated.resources.post_uploading
import com.doubleclick.marktinhome.generated.resources.save
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * Writing a post in group [groupId], or editing one: [postJson] is the post being edited, as JSON
 * (Voyager saves screens as java.io.Serializable on Android, and Post is not), null for a new post.
 * Once saved the editor closes and the group's page shows the post.
 */
class PostEditorScreen(
    private val groupId: Long,
    private val postJson: String?
) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val post = remember(postJson) { postJson?.let { json().decodeFromString<Post>(it) } }
        val viewModel = koinScreenModel<PostEditorViewModel> { parametersOf(groupId, post) }
        val state by viewModel.state.collectAsState()
        val showMessage: (String) -> Unit = { viewModel.onEvent(PostEditorEvent.Message(it)) }
        val photosPicker = rememberImagesPicker(
            maxCount = state.photosLeft,
            onPicked = { viewModel.onEvent(PostEditorEvent.AddPhotos(it)) },
            onFailed = showMessage
        )
        val videoPicker = rememberVideoPicker(onPicked = { viewModel.onEvent(PostEditorEvent.AddVideo(it)) }, onFailed = showMessage)
        // Saved: rotating the screen keeps the question open.
        var askDiscard by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(state.savedPostId) {
            if (state.savedPostId != null) navigator.pop()
        }

        // A draft, or files still uploading, ask first; once the request is out it goes on by itself.
        val leave: () -> Unit = {
            if (state.hasDraft || (state.isPosting && !state.requestSent)) askDiscard = true else navigator.pop()
        }
        SystemBackHandler(enabled = state.isPosting || state.hasDraft) { leave() }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(
                    title = stringResource(if (state.isEditing) Res.string.post_editor_edit_title else Res.string.post_editor_new_title),
                    onBack = { leave() }
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                ) {
                    val bodyError = state.fieldErrors["body"]
                    OutlinedTextField(
                        value = state.body,
                        onValueChange = { viewModel.onEvent(PostEditorEvent.BodyChanged(it)) },
                        placeholder = { Text(stringResource(Res.string.post_body_hint)) },
                        isError = bodyError != null,
                        supportingText = {
                            Row(Modifier.fillMaxWidth()) {
                                Text(bodyError?.getErrorMessage(isError = true).orEmpty(), modifier = Modifier.weight(1f))
                                Text("${state.body.length}/$POST_BODY_MAX")
                            }
                        },
                        enabled = !state.isPosting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp)
                    )
                    if (state.droppedAttachments > 0) {
                        Text(
                            pluralStringResource(Res.plurals.post_unknown_dropped, state.droppedAttachments, state.droppedAttachments),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                        OutlinedButton(onClick = { photosPicker.launch() }, enabled = state.canAddPhotos) {
                            Icon(AppIcons.Photo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(Res.string.post_add_photos), modifier = Modifier.padding(start = Dimens.spaceXs))
                        }
                        OutlinedButton(onClick = { videoPicker.launch() }, enabled = state.canAddVideo) {
                            Icon(AppIcons.Video, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(Res.string.post_add_video), modifier = Modifier.padding(start = Dimens.spaceXs))
                        }
                    }
                    if (state.items.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
                        ) {
                            state.items.forEach { item ->
                                MediaThumb(
                                    item,
                                    onRemove = { viewModel.onEvent(PostEditorEvent.Remove(item.id)) },
                                    enabled = !state.isPosting
                                )
                            }
                        }
                    }
                    if (state.isPosting) {
                        Text(
                            if (state.isUploading) stringResource(Res.string.post_uploading, state.uploaded + 1, state.toUpload)
                            else stringResource(Res.string.post_posting),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PrimaryButton(
                        stringResource(if (state.isEditing) Res.string.save else Res.string.post_publish),
                        onClick = { viewModel.onEvent(PostEditorEvent.Post) },
                        enabled = !state.isPosting,
                        loading = state.isPosting
                    )
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(PostEditorEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (askDiscard) {
            DiscardPostDialog(
                onDiscard = {
                    askDiscard = false
                    viewModel.onEvent(PostEditorEvent.Discard)
                    navigator.pop()
                },
                onDismiss = { askDiscard = false }
            )
        }
    }
}

/** A photo or video of the post being written, with its remove button. */
@Composable
private fun MediaThumb(item: EditorMedia, onRemove: () -> Unit, enabled: Boolean) {
    val isVideo = item.type == PostMediaType.VIDEO
    val description = stringResource(if (isVideo) Res.string.message_preview_video else Res.string.message_preview_photo)
    Box(Modifier.size(ThumbSize).clip(RoundedCornerShape(Dimens.spaceSm)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        when (item) {
            // A picked video has no frame to show before it is uploaded: its icon stands in.
            is EditorMedia.Local -> if (!isVideo) {
                AsyncImage(
                    model = item.bytes,
                    contentDescription = description,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            is EditorMedia.Remote -> RemoteImage(url = item.url, contentDescription = description, modifier = Modifier.fillMaxSize())
        }
        if (isVideo) {
            Icon(
                AppIcons.Play,
                contentDescription = description,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .padding(8.dp)
            )
        }
        IconButton(
            onClick = onRemove,
            enabled = enabled,
            modifier = Modifier.align(Alignment.TopEnd).size(36.dp)
        ) {
            Icon(
                AppIcons.Close,
                contentDescription = stringResource(Res.string.post_remove_media),
                tint = Color.White,
                modifier = Modifier.size(22.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(3.dp)
            )
        }
    }
}

/** "Discard this post?" when leaving with a draft, or while its files are still uploading. */
@Composable
private fun DiscardPostDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.post_discard_title)) },
        text = { Text(stringResource(Res.string.post_discard_message)) },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text(stringResource(Res.string.post_discard)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.post_keep_editing)) }
        }
    )
}

private val ThumbSize = 96.dp
