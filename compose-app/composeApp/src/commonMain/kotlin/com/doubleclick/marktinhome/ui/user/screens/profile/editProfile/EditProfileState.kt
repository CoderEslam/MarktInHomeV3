package com.doubleclick.marktinhome.ui.user.screens.profile.editProfile

import androidx.compose.ui.text.input.TextFieldValue

data class EditProfileState(
    val name: TextFieldValue = TextFieldValue(),
    val phone: TextFieldValue = TextFieldValue(),
    val address: TextFieldValue = TextFieldValue(),
    /** The `PUT me` is in flight: further save taps are ignored. */
    val isSaving: Boolean = false,
    /** Saved: the screen goes back. */
    val saved: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)
