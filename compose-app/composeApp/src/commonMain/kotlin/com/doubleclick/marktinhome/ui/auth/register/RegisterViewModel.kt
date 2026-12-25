package com.doubleclick.marktinhome.ui.auth.register

import androidx.compose.ui.text.input.TextFieldValue
import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.core.validation.firstInvalid
import com.doubleclick.marktinhome.core.validation.isValidEmail
import com.doubleclick.marktinhome.core.validation.isValidNewPassword
import kotlinx.coroutines.launch

class RegisterViewModel(
    private val authUseCase: AuthUseCase,
    private val settingsManager: SettingsManager
) : BaseViewModel<RegisterState, RegisterEvent>(RegisterState()) {

    override fun onEvent(event: RegisterEvent) {
        when (event) {
            is RegisterEvent.Name -> updateState { it.copy(name = event.name, fieldErrors = it.fieldErrors - "name") }
            is RegisterEvent.Email -> updateState { it.copy(email = event.email, fieldErrors = it.fieldErrors - "email") }
            is RegisterEvent.Phone -> updateState { it.copy(phone = event.phone, fieldErrors = it.fieldErrors - "phone") }
            is RegisterEvent.Password -> updateState { it.copy(password = event.password, fieldErrors = it.fieldErrors - "password") }
            is RegisterEvent.ConfirmPassword -> updateState { it.copy(confirmPassword = event.confirmPassword) }
            is RegisterEvent.PasswordVisible -> updateState { it.copy(passwordVisible = event.show) }
            is RegisterEvent.Register -> register()
            is RegisterEvent.NavigationHandled -> updateState { it.copy(loggedIn = false) }
            is RegisterEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun register() = screenModelScope.launch {
        if (currentState.isLoading) return@launch
        val error = with(currentState) {
            firstInvalid(
                name.text.isNotBlank() to "name_empty",
                email.text.isNotBlank() to "email_empty",
                email.text.isValidEmail() to "invalid_email",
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
        authUseCase.register(
            RegisterRequest(
                name = currentState.name.text.trim(),
                email = currentState.email.text.trim(),
                password = currentState.password.text,
                phone = currentState.phone.text.trim().ifEmpty { null }
            )
        ) { response ->
            when (response) {
                is RequestState.Error -> updateState {
                    val display = response.toErrorDisplay(setOf("name", "email", "phone", "password"))
                    it.copy(
                        isLoading = false,
                        loggedIn = false,
                        message = display.message,
                        fieldErrors = display.fieldErrors
                    )
                }

                else -> response.handelState(
                    onLoading = { updateState { it.copy(isLoading = true, loggedIn = false, message = "", fieldErrors = emptyMap()) } },
                    onSuccess = { body ->
                        val auth = body.data
                        if (auth == null || auth.accessToken.isEmpty()) {
                            updateState { it.copy(isLoading = false, message = "server_error_or_internet_connection_problem") }
                        } else {
                            settingsManager.saveSession(auth.accessToken, auth.user)
                            // This device's push token now belongs to this account (no-op without Firebase).
                            PushSync.registerCurrentToken()
                            updateState {
                                it.copy(isLoading = false, loggedIn = true, password = TextFieldValue(), confirmPassword = TextFieldValue())
                            }
                        }
                    },
                    onError = {}
                )
            }
        }
    }
}
