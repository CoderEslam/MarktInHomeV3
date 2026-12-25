package com.doubleclick.marktinhome.ui.auth.login

import androidx.compose.ui.text.input.TextFieldValue
import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.push.PushSync
import com.doubleclick.marktinhome.core.validation.firstInvalid
import com.doubleclick.marktinhome.core.validation.isValidEmail
import kotlinx.coroutines.launch

class LoginViewModel(
    private val authUseCase: AuthUseCase,
    private val settingsManager: SettingsManager,
    private val deviceName: String? = null
) : BaseViewModel<LoginState, LoginEvent>(LoginState()) {

    override fun onEvent(event: LoginEvent) {
        when (event) {
            is LoginEvent.Email -> updateState { it.copy(email = event.email, fieldErrors = it.fieldErrors - "email") }
            is LoginEvent.Password -> updateState { it.copy(password = event.password, fieldErrors = it.fieldErrors - "password") }
            is LoginEvent.PasswordVisible -> updateState { it.copy(passwordVisible = event.show) }
            is LoginEvent.Login -> login()
            // The screen has acted on loggedIn: a later visit must not route again.
            is LoginEvent.NavigationHandled -> updateState { it.copy(loggedIn = false) }
            is LoginEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun login() = screenModelScope.launch {
        if (currentState.isLoading) return@launch
        val error = firstInvalid(
            currentState.email.text.isNotBlank() to "email_empty",
            currentState.email.text.isValidEmail() to "invalid_email",
            currentState.password.text.isNotEmpty() to "password_empty",
        )
        if (error != null) {
            updateState { it.copy(message = error, failedAttempts = it.failedAttempts + 1) }
            return@launch
        }
        authUseCase.login(
            LoginRequest(
                email = currentState.email.text.trim(),
                password = currentState.password.text,
                deviceName = deviceName
            )
        ) { response ->
            when (response) {
                is RequestState.Error -> updateState {
                    val display = response.toErrorDisplay(setOf("email", "password"))
                    it.copy(
                        isLoading = false,
                        loggedIn = false,
                        message = display.message,
                        fieldErrors = display.fieldErrors,
                        failedAttempts = it.failedAttempts + 1
                    )
                }

                else -> response.handelState(
                    onLoading = { updateState { it.copy(isLoading = true, loggedIn = false, message = "", fieldErrors = emptyMap()) } },
                    onSuccess = { body ->
                        val auth = body.data
                        if (auth == null || auth.accessToken.isEmpty()) {
                            updateState { it.copy(isLoading = false, message = "server_error_or_internet_connection_problem") }
                        } else {
                            // Saved before the screen sees loggedIn: it navigates away at once.
                            settingsManager.saveSession(auth.accessToken, auth.user)
                            // This device's push token now belongs to this account (no-op without Firebase).
                            PushSync.registerCurrentToken()
                            updateState { it.copy(isLoading = false, loggedIn = true, password = TextFieldValue()) }
                        }
                    },
                    onError = {}
                )
            }
        }
    }
}
