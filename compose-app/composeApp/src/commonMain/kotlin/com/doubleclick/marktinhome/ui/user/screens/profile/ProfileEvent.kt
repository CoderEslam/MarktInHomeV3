package com.doubleclick.marktinhome.ui.user.screens.profile

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface ProfileEvent {
    data class AvatarPicked(val image: PickedImage) : ProfileEvent
    data object AskLogout : ProfileEvent
    data object DismissLogout : ProfileEvent
    data object ConfirmLogout : ProfileEvent
    data class Message(val message: String) : ProfileEvent
}
