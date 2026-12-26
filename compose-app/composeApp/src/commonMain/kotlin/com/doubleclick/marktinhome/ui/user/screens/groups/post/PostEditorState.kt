package com.doubleclick.marktinhome.ui.user.screens.groups.post

import com.doubleclick.domain.model.group.PostMediaType

/** The longest text a post may have, as the backend checks. */
const val POST_BODY_MAX = 5000

/** A post has 1 to 10 photos, or exactly one video. */
const val POST_MAX_PHOTOS = 10

/** One photo or video in the editor, in the post's order; [id] is the editor's own. */
sealed interface EditorMedia {
    val id: Long
    val type: PostMediaType

    /** Already on the server: the edited post's own media, or a picked file once uploaded. */
    data class Remote(override val id: Long, val url: String, override val type: PostMediaType) : EditorMedia

    /** Picked and not uploaded yet (or its upload failed): "Post" uploads it first. */
    class Local(
        override val id: Long,
        val bytes: ByteArray,
        val fileName: String,
        val mimeType: String,
        override val type: PostMediaType
    ) : EditorMedia
}

data class PostEditorState(
    val body: String = "",
    val items: List<EditorMedia> = emptyList(),
    /** The uploads and the request are running: further taps are ignored. */
    val isPosting: Boolean = false,
    /** Picked files uploaded so far, of [toUpload] (every file picked here): "Uploading 2 of 3". */
    val uploaded: Int = 0,
    val toUpload: Int = 0,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Resource key (local check) or the server's text, per field (`body`). */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Editing a post (Save), not writing a new one (Post). */
    val isEditing: Boolean = false,
    /** The create or update request is out: leaving now still saves the post, so Back asks nothing. */
    val requestSent: Boolean = false,
    /** Saved and handed back to the feed: the editor closes. */
    val savedPostId: Long? = null,
    /** Attachments of the edited post this app can't show: saving drops them, and the editor says so. */
    val droppedAttachments: Int = 0,
    /** The text and media the editor opened with (empty for a new post): anything else is a draft. */
    val originalBody: String = "",
    val originalMediaIds: List<Long> = emptyList()
) {
    private val photoCount: Int get() = items.count { it.type == PostMediaType.IMAGE }
    private val hasVideo: Boolean get() = items.any { it.type == PostMediaType.VIDEO }

    /** How many more photos may be picked. */
    val photosLeft: Int get() = if (hasVideo) 0 else POST_MAX_PHOTOS - photoCount

    /** Photos and a video don't mix, and a post has at most [POST_MAX_PHOTOS] photos. */
    val canAddPhotos: Boolean get() = !isPosting && photosLeft > 0

    /** Only when there is no media yet: a video is the post's only one. */
    val canAddVideo: Boolean get() = !isPosting && items.isEmpty()

    /** Uploading picked files (not sending the post yet). */
    val isUploading: Boolean get() = isPosting && uploaded < toUpload

    /** Text or media that leaving would lose (not while posting): Back asks "Discard this post?" first. */
    val hasDraft: Boolean get() = !isPosting && (body.trim() != originalBody.trim() || items.map { it.id } != originalMediaIds)
}
