package com.doubleclick.marktinhome.ui.auth.login

import androidx.compose.ui.text.input.TextFieldValue

sealed interface LoginEvent {
    data class Email(val email: TextFieldValue) : LoginEvent
    data class Password(val password: TextFieldValue) : LoginEvent
    data class PasswordVisible(val show: Boolean) : LoginEvent
    data object Login : LoginEvent
    data object NavigationHandled : LoginEvent
    data class Message(val message: String) : LoginEvent
}
