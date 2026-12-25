package com.doubleclick.marktinhome.ui.auth.register

import androidx.compose.ui.text.input.TextFieldValue

sealed interface RegisterEvent {
    data class Name(val name: TextFieldValue) : RegisterEvent
    data class Email(val email: TextFieldValue) : RegisterEvent
    data class Phone(val phone: TextFieldValue) : RegisterEvent
    data class Password(val password: TextFieldValue) : RegisterEvent
    data class ConfirmPassword(val confirmPassword: TextFieldValue) : RegisterEvent
    data class PasswordVisible(val show: Boolean) : RegisterEvent
    data object Register : RegisterEvent
    data object NavigationHandled : RegisterEvent
    data class Message(val message: String) : RegisterEvent
}
