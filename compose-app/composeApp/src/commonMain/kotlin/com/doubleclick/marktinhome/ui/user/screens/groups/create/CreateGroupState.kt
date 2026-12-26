package com.doubleclick.marktinhome.ui.user.screens.groups.create

import com.doubleclick.marktinhome.core.image.PickedImage

data class CreateGroupState(
    /** 1: name and details, 2: the group photo, 3: the cover photo. */
    val step: Int = 1,
    val name: String = "",
    val details: String = "",
    /** Chosen, not sent yet: nothing is uploaded before "Create". */
    val image: PickedImage? = null,
    val cover: PickedImage? = null,
    /**
     * Already uploaded by a "Create" that failed later: the bytes are dropped, the URL is sent on the
     * next try (and shown as the preview).
     */
    val imageUrl: String? = null,
    val coverUrl: String? = null,
    /** The uploads and the `POST groups` are in flight: further taps are ignored. */
    val isCreating: Boolean = false,
    /** Resource key (local check) or the server's text, per field. */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    /** Created: the screen is replaced with this group's page. */
    val createdGroupId: Long? = null
)
