package com.doubleclick.marktinhome.ui.user.screens.groups.create

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface CreateGroupEvent {
    data class NameChanged(val text: String) : CreateGroupEvent
    data class DetailsChanged(val text: String) : CreateGroupEvent
    /** Step 1 is checked before step 2 opens; step 2 goes on with the chosen photo. */
    data object Next : CreateGroupEvent
    data object Back : CreateGroupEvent
    data class PickImage(val image: PickedImage) : CreateGroupEvent
    data class PickCover(val image: PickedImage) : CreateGroupEvent
    /** Goes on without the photo of this step. */
    data object Skip : CreateGroupEvent
    data object Create : CreateGroupEvent
    data class Message(val message: String) : CreateGroupEvent
}
