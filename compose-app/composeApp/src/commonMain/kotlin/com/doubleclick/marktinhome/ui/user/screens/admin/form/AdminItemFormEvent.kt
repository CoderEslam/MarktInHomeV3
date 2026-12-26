package com.doubleclick.marktinhome.ui.user.screens.admin.form

import com.doubleclick.marktinhome.core.image.PickedImage

sealed interface AdminItemFormEvent {
    data class NameChanged(val text: String) : AdminItemFormEvent
    data class TextChanged(val text: String) : AdminItemFormEvent
    data class SortOrderChanged(val text: String) : AdminItemFormEvent
    data class ParentChosen(val id: Long) : AdminItemFormEvent
    data class PickImage(val image: PickedImage) : AdminItemFormEvent
    data object RemoveImage : AdminItemFormEvent
    data object ReloadParents : AdminItemFormEvent
    data object Save : AdminItemFormEvent
    data class Message(val message: String) : AdminItemFormEvent
}
