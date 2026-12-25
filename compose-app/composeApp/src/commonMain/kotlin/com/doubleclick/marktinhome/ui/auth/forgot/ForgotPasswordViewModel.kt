package com.doubleclick.marktinhome.ui.auth.forgot

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.validation.firstInvalid
import com.doubleclick.marktinhome.core.validation.isValidEmail
import com.doubleclick.marktinhome.core.validation.isValidNewPassword
import kotlinx.coroutines.launch

/**
 * Forgot-password flow (e-mail -> code + new password). One instance per navigator, shared by
 * ForgotPasswordScreen and ResetPasswordScreen so the e-mail typed in step 1 reaches step 2.
 */
class ForgotPasswordViewModel(
    private val authUseCase: AuthUseCase
) : BaseViewModel<ForgotPasswordState, ForgotPasswordEvent>(ForgotPasswordState()) {

    override fun onEvent(event: ForgotPasswordEvent) {
        when (event) {
            is ForgotPasswordEvent.Email -> updateState { it.copy(email = event.email) }
            is ForgotPasswordEvent.Code -> updateState { it.copy(code = event.code, fieldErrors = it.fieldErrors - "code") }
            is ForgotPasswordEvent.Password -> updateState { it.copy(password = event.password, fieldErrors = it.fieldErrors - "password") }
            is ForgotPasswordEvent.ConfirmPassword -> updateState { it.copy(confirmPassword = event.confirmPassword) }
            is ForgotPasswordEvent.PasswordVisible -> updateState { it.copy(passwordVisible = event.show) }
            is ForgotPasswordEvent.SendEmail -> sendEmail()
            is ForgotPasswordEvent.ResetPassword -> resetPassword()
            // After a finished reset the whole flow starts clean, so reopening it shows empty fields.
            is ForgotPasswordEvent.NavigationHandled -> updateState {
                if (it.done) ForgotPasswordState() else it.copy(codeSent = false)
            }
            is ForgotPasswordEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun sendEmail() = screenModelScope.launch {
        if (currentState.isLoading) return@launch
        val error = firstInvalid(
            currentState.email.text.isNotBlank() to "email_empty",
            currentState.email.text.isValidEmail() to "invalid_email",
        )
        if (error != null) {
            updateState { it.copy(message = error) }
            return@launch
        }
        authUseCase.forgotPassword(ForgotPasswordRequest(currentState.email.text.trim())) { response ->
            when (response) {
                is RequestState.Error -> updateState {
                    val fields = response.firstFieldErrors()
                    it.copy(isLoading = false, message = if (fields.isEmpty()) response.message else "", fieldErrors = fields)
                }

                else -> response.handelState(
                    onLoading = { updateState { it.copy(isLoading = true, message = "", fieldErrors = emptyMap()) } },
                    onSuccess = { updateState { it.copy(isLoading = false, codeSent = true) } },
                    onError = {}
                )
            }
        }
    }

    private fun resetPassword() = screenModelScope.launch {
        if (currentState.isLoading) return@launch
        val error = with(currentState) {
            firstInvalid(
                code.text.isNotBlank() to "code_empty",
                password.text.isNotEmpty() to "password_empty",
                password.text.isValidNewPassword() to "password_length",
                confirmPassword.text.isNotEmpty() to "confirm_password_empty",
                (password.text == confirmPassword.text) to "password_not_match",
            )
        }
        if (error != null) {
            updateState { it.copy(message = error) }
            return@launch
        }
        authUseCase.resetPassword(
            ResetPasswordRequest(
                email = currentState.email.text.trim(),
                code = currentState.code.text.trim(),
                password = currentState.password.text
            )
        ) { response ->
            when (response) {
                is RequestState.Error -> updateState {
                    val fields = response.firstFieldErrors()
                    it.copy(isLoading = false, message = if (fields.isEmpty()) response.message else "", fieldErrors = fields)
                }

                else -> response.handelState(
                    onLoading = { updateState { it.copy(isLoading = true, message = "", fieldErrors = emptyMap()) } },
                    onSuccess = { updateState { it.copy(isLoading = false, done = true) } },
                    onError = {}
                )
            }
        }
    }

    private fun RequestState.Error.firstFieldErrors(): Map<String, String> =
        fieldErrors.mapValues { (_, messages) -> messages.first() }
}
