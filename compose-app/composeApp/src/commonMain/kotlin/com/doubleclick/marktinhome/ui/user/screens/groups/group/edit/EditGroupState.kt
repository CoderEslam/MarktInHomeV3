package com.doubleclick.marktinhome.ui.user.screens.groups.group.edit

import com.doubleclick.marktinhome.core.image.PickedImage

data class EditGroupState(
    /** The group is loading to fill the form. */
    val isLoading: Boolean = true,
    /** Loading the group failed: the error view with Retry. */
    val error: String = "",
    val name: String = "",
    val details: String = "",
    /** The saved photo / cover, sent back as they are; null once removed. */
    val imageUrl: String? = null,
    val coverUrl: String? = null,
    /** A new photo / cover chosen here, uploaded on Save (then dropped: its URL moves to [imageUrl] / [coverUrl]). */
    val newImage: PickedImage? = null,
    val newCover: PickedImage? = null,
    /** The uploads and the `PUT groups/{id}` are in flight: further taps are ignored. */
    val isSaving: Boolean = false,
    /** Saved: the screen goes back. */
    val saved: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Resource key (local check) or the server's text, per field. */
    val fieldErrors: Map<String, String> = emptyMap()
)
