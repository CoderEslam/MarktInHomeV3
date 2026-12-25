package com.doubleclick.marktinhome.ui.auth.forgot

import androidx.compose.ui.text.input.TextFieldValue

sealed interface ForgotPasswordEvent {
    data class Email(val email: TextFieldValue) : ForgotPasswordEvent
    data class Code(val code: TextFieldValue) : ForgotPasswordEvent
    data class Password(val password: TextFieldValue) : ForgotPasswordEvent
    data class ConfirmPassword(val confirmPassword: TextFieldValue) : ForgotPasswordEvent
    data class PasswordVisible(val show: Boolean) : ForgotPasswordEvent
    data object SendEmail : ForgotPasswordEvent
    data object ResetPassword : ForgotPasswordEvent

    // Sent once a screen has acted on codeSent, so coming back does not navigate again.
    data object NavigationHandled : ForgotPasswordEvent
    data class Message(val message: String) : ForgotPasswordEvent
}
