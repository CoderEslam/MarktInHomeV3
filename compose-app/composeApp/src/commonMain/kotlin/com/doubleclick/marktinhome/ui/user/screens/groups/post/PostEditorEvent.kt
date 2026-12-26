package com.doubleclick.marktinhome.ui.user.screens.groups.post

import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.core.media.PickedFile

sealed interface PostEditorEvent {
    data class BodyChanged(val text: String) : PostEditorEvent
    data class AddPhotos(val photos: List<PickedImage>) : PostEditorEvent
    data class AddVideo(val video: PickedFile) : PostEditorEvent
    data class Remove(val id: Long) : PostEditorEvent
    /** "Post" or "Save": uploads what is not uploaded yet, then sends the post. */
    data object Post : PostEditorEvent
    /** The user left while the files were uploading: the post is not sent. */
    data object Discard : PostEditorEvent
    data class Message(val message: String) : PostEditorEvent
}
