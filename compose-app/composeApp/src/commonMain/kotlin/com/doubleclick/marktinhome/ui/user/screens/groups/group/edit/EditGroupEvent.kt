package com.doubleclick.marktinhome.ui.user.screens.groups.group.edit

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface EditGroupEvent {
    data class NameChanged(val text: String) : EditGroupEvent
    data class DetailsChanged(val text: String) : EditGroupEvent
    data class PickImage(val image: PickedImage) : EditGroupEvent
    data class PickCover(val image: PickedImage) : EditGroupEvent
    data object RemoveImage : EditGroupEvent
    data object RemoveCover : EditGroupEvent
    data object Save : EditGroupEvent
    data object Retry : EditGroupEvent
    data class Message(val message: String) : EditGroupEvent
}
