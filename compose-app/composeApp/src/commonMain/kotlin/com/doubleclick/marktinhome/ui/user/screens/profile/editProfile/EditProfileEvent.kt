package com.doubleclick.marktinhome.ui.user.screens.profile.editProfile

import androidx.compose.ui.text.input.TextFieldValue

sealed interface EditProfileEvent {
    data class Name(val value: TextFieldValue) : EditProfileEvent
    data class Phone(val value: TextFieldValue) : EditProfileEvent
    data class Address(val value: TextFieldValue) : EditProfileEvent
    data object Save : EditProfileEvent
    data class Message(val message: String) : EditProfileEvent
}
