package com.doubleclick.marktinhome.ui.auth.forgot

import androidx.compose.ui.text.input.TextFieldValue

data class ForgotPasswordState(
    val email: TextFieldValue = TextFieldValue(),
    val code: TextFieldValue = TextFieldValue(),
    val password: TextFieldValue = TextFieldValue(),
    val confirmPassword: TextFieldValue = TextFieldValue(),
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false,
    /** Step 1 done: the screen opens the code + new password step once, then sends NavigationHandled. */
    val codeSent: Boolean = false,
    /** Step 2 done: the screen goes back to Login. */
    val done: Boolean = false,
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)
