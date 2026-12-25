package com.doubleclick.marktinhome.ui.auth.register

import androidx.compose.ui.text.input.TextFieldValue

data class RegisterState(
    val name: TextFieldValue = TextFieldValue(),
    val email: TextFieldValue = TextFieldValue(),
    val phone: TextFieldValue = TextFieldValue(),
    val password: TextFieldValue = TextFieldValue(),
    /** Must match [password]; checked in the app, never sent to the API. */
    val confirmPassword: TextFieldValue = TextFieldValue(),
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val loggedIn: Boolean = false,
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)
