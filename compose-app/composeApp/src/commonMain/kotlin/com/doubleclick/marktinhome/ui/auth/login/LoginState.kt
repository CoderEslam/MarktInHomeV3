package com.doubleclick.marktinhome.ui.auth.login

import androidx.compose.ui.text.input.TextFieldValue

data class LoginState(
    val email: TextFieldValue = TextFieldValue(),
    val password: TextFieldValue = TextFieldValue(),
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val loggedIn: Boolean = false,
    /** A string-resource key, a [com.doubleclick.domain.ServerMessage] text or a raw body; show it with `getErrorMessage`. */
    val message: String = "",
    /** First 422 message per field name, shown under that field. */
    val fieldErrors: Map<String, String> = emptyMap(),
    /** Grows on every failed attempt; drives the form's shake. */
    val failedAttempts: Int = 0
)
