package com.doubleclick.marktinhome.ui.user.screens.groups.post

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostMedia
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.domain.model.group.PostRequest
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.mediaProblem
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.POST_GONE_KEY
import com.doubleclick.marktinhome.ui.user.screens.groups.uploadFile
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Writes a new post in group [groupId], or edits [editedPost]: text, and 1 to 10 photos or one video.
 * Nothing is sent before "Post": then the picked files are uploaded one by one, in order, and the post
 * is created (or updated) with their URLs. A failed upload stops there with everything kept: the files
 * already uploaded keep their URLs, and "Post" again goes on from the one that failed. The saved post
 * is handed back to the group's page through [GroupUpdates].
 */
class PostEditorViewModel(
    private val groupUseCase: GroupUseCase,
    private val uploadUseCase: UploadUseCase,
    private val groupId: Long,
    private val editedPost: Post?
) : BaseViewModel<PostEditorState, PostEditorEvent>(
    PostEditorState(
        body = editedPost?.body.orEmpty(),
        // Media this app cannot show is left out: it could not be sent back either (the editor says so).
        items = editedPost?.media.orEmpty().filter { it.type != PostMediaType.UNKNOWN }
            .mapIndexed { index, media -> EditorMedia.Remote(index.toLong() + 1, media.url, media.type) },
        isEditing = editedPost != null,
        droppedAttachments = editedPost?.media.orEmpty().count { it.type == PostMediaType.UNKNOWN },
        originalBody = editedPost?.body.orEmpty(),
        originalMediaIds = (1L..editedPost?.media.orEmpty().count { it.type != PostMediaType.UNKNOWN }).toList()
    )
) {

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), and it keeps one post per tap.
    private var posting = false
    private var discarded = false
    private var nextId = currentState.items.size.toLong() + 1
    // The files picked in this editor (still there), uploaded or not: "Uploading 2 of 3" counts them all.
    private val pickedIds = mutableSetOf<Long>()

    override fun onEvent(event: PostEditorEvent) {
        when (event) {
            is PostEditorEvent.BodyChanged -> updateState { it.copy(body = event.text, fieldErrors = it.fieldErrors - "body") }
            is PostEditorEvent.AddPhotos -> addPhotos(event.photos)
            is PostEditorEvent.AddVideo -> addVideo(event.video.bytes, event.video.fileName, event.video.mimeType)
            is PostEditorEvent.Remove -> if (!posting) {
                pickedIds -= event.id
                updateState { it.copy(items = it.items.filterNot { item -> item.id == event.id }) }
            }
            PostEditorEvent.Post -> post()
            PostEditorEvent.Discard -> discarded = true
            is PostEditorEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    /** Adds the photos that fit (photos only, at most [POST_MAX_PHOTOS]); the rest are refused with a message. */
    private fun addPhotos(photos: List<PickedImage>) {
        if (posting || photos.isEmpty()) return
        val now = currentState
        if (now.items.any { it.type == PostMediaType.VIDEO }) {
            updateState { it.copy(message = "post_photos_or_video") }
            return
        }
        val problems = photos.mapNotNull { mediaProblem(MessageType.IMAGE, it.mimeType, it.bytes.size) }
        val accepted = photos.filter { mediaProblem(MessageType.IMAGE, it.mimeType, it.bytes.size) == null }
        val fitting = accepted.take(now.photosLeft.coerceAtLeast(0))
        val message = problems.firstOrNull() ?: "post_too_many_photos".takeIf { fitting.size < accepted.size }
        val added = fitting.map { EditorMedia.Local(nextId++, it.bytes, it.fileName, it.mimeType, PostMediaType.IMAGE) }
        pickedIds += added.map { it.id }
        updateState { it.copy(items = it.items + added, message = message ?: it.message) }
    }

    /** A video is the post's only media: refused next to photos or another video. */
    private fun addVideo(bytes: ByteArray, fileName: String, mimeType: String) {
        if (posting) return
        mediaProblem(MessageType.VIDEO, mimeType, bytes.size)?.let { key ->
            updateState { it.copy(message = key) }
            return
        }
        if (!currentState.canAddVideo) {
            updateState { it.copy(message = "post_photos_or_video") }
            return
        }
        val video = EditorMedia.Local(nextId++, bytes, fileName, mimeType, PostMediaType.VIDEO)
        pickedIds += video.id
        updateState { it.copy(items = listOf(video)) }
    }

    /** The app's own check before anything is sent; null when the post can go. */
    private fun problem(state: PostEditorState): Pair<String, String?>? {
        val body = state.body.trim()
        return when {
            body.length > POST_BODY_MAX -> "post_body_too_long" to "body"
            body.isEmpty() && state.items.isEmpty() -> "post_empty" to null
            else -> null
        }
    }

    private fun post() {
        if (posting || currentState.savedPostId != null) return
        problem(currentState)?.let { (key, field) ->
            updateState { if (field != null) it.copy(fieldErrors = it.fieldErrors + (field to key)) else it.copy(message = key) }
            return
        }
        posting = true
        discarded = false
        val alreadyUploaded = currentState.items.count { it is EditorMedia.Remote && it.id in pickedIds }
        updateState {
            it.copy(isPosting = true, uploaded = alreadyUploaded, toUpload = pickedIds.size, message = "", fieldErrors = emptyMap())
        }
        screenModelScope.launch {
            // Leaving the screen does not cancel a post the user asked for (Discard stops it before it is sent).
            withContext(NonCancellable) {
                try {
                    while (true) {
                        if (discarded) return@withContext
                        // Read from the state each time: once a file is uploaded nothing holds its bytes any more.
                        val file = currentState.items.firstNotNullOfOrNull { it as? EditorMedia.Local } ?: break
                        val url = uploadUseCase.uploadFile(file.bytes, file.fileName, file.mimeType) { message ->
                            updateState { it.copy(message = message) }
                        } ?: return@withContext
                        // Uploaded: from now on only its URL is kept, so "Post" again never uploads it twice.
                        updateState {
                            it.copy(
                                items = it.items.map { item -> if (item.id == file.id) EditorMedia.Remote(file.id, url, file.type) else item },
                                uploaded = it.uploaded + 1
                            )
                        }
                    }
                    if (discarded) return@withContext
                    send()
                } finally {
                    posting = false
                    updateState { it.copy(isPosting = false, requestSent = false) }
                }
            }
        }
    }

    /** `POST groups/{id}/posts` or `PUT posts/{id}` with every item uploaded, in the editor's order. */
    private suspend fun send() {
        val state = currentState
        val request = PostRequest(
            body = state.body.trim().ifEmpty { null },
            media = state.items.filterIsInstance<EditorMedia.Remote>().map { PostMedia(it.url, it.type) }
        )
        updateState { it.copy(requestSent = true) }
        val answer: (RequestState<ApiBaseResponse<Post>>) -> Unit = { response ->
            when (response) {
                is RequestState.Success -> {
                    val saved = response.data.data
                    if (saved == null || saved.id == 0L) {
                        updateState { it.copy(message = GENERIC_ERROR_KEY) }
                    } else {
                        GroupUpdates.postSaved(saved, isNew = editedPost == null)
                        updateState { it.copy(savedPostId = saved.id) }
                    }
                }
                is RequestState.Error -> if (response.code == StatusCode.NotFound) {
                    // The edited post was deleted meanwhile: the feed takes it away too.
                    editedPost?.let { gone -> GroupUpdates.postGone(gone.id) }
                    updateState { it.copy(message = POST_GONE_KEY) }
                } else {
                    val display = response.toErrorDisplay(POST_FORM_FIELDS)
                    updateState {
                        it.copy(
                            message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                            fieldErrors = display.fieldErrors
                        )
                    }
                }
                else -> Unit
            }
        }
        val edited = editedPost
        if (edited != null) groupUseCase.updatePost(edited.id, request, answer)
        else groupUseCase.createPost(groupId, request, answer)
    }

    companion object {
        /** The form field a 422 on a post can name and the editor shows under it. */
        private val POST_FORM_FIELDS = setOf("body")
    }
}
