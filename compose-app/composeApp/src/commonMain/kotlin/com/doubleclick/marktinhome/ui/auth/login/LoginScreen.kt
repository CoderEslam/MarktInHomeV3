package com.doubleclick.marktinhome.ui.auth.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.session.routeAfterLogin
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.email
import com.doubleclick.marktinhome.generated.resources.forgot_password_link
import com.doubleclick.marktinhome.generated.resources.login_subtitle
import com.doubleclick.marktinhome.generated.resources.login_title
import com.doubleclick.marktinhome.generated.resources.no_account_prompt
import com.doubleclick.marktinhome.generated.resources.password
import com.doubleclick.marktinhome.generated.resources.sign_in
import com.doubleclick.marktinhome.generated.resources.new_user
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.components.AuthFooterLink
import com.doubleclick.marktinhome.ui.auth.components.AuthHeader
import com.doubleclick.marktinhome.ui.auth.components.AuthMessage
import com.doubleclick.marktinhome.ui.auth.components.AuthTextField
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordScreen
import com.doubleclick.marktinhome.ui.auth.register.RegisterScreen
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import androidx.compose.ui.text.input.KeyboardType
import dev.glint.compose.interaction.shake
import org.jetbrains.compose.resources.stringResource

class LoginScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<LoginViewModel>()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.loggedIn) {
            if (state.loggedIn) {
                viewModel.onEvent(LoginEvent.NavigationHandled)
                routeAfterLogin(navigator)
            }
        }

        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            ) {
                AuthHeader(
                    title = stringResource(Res.string.login_title),
                    subtitle = stringResource(Res.string.login_subtitle)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                    modifier = Modifier
                        .padding(Dimens.screenPadding)
                        // The form shakes on every failed attempt.
                        .shake(trigger = state.failedAttempts)
                ) {
                    AuthTextField(
                        value = state.email,
                        onValueChange = { viewModel.onEvent(LoginEvent.Email(it)) },
                        label = stringResource(Res.string.email),
                        error = state.fieldErrors["email"],
                        keyboardType = KeyboardType.Email
                    )
                    AuthTextField(
                        value = state.password,
                        onValueChange = { viewModel.onEvent(LoginEvent.Password(it)) },
                        label = stringResource(Res.string.password),
                        error = state.fieldErrors["password"],
                        isPassword = true,
                        passwordVisible = state.passwordVisible,
                        onTogglePassword = { viewModel.onEvent(LoginEvent.PasswordVisible(!state.passwordVisible)) }
                    )
                    TextButton(
                        onClick = { navigator.push(ForgotPasswordScreen()) },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(stringResource(Res.string.forgot_password_link)) }
                    PrimaryButton(
                        text = stringResource(Res.string.sign_in),
                        onClick = { viewModel.onEvent(LoginEvent.Login) },
                        loading = state.isLoading
                    )
                    AuthFooterLink(
                        prompt = stringResource(Res.string.no_account_prompt),
                        action = stringResource(Res.string.new_user)
                    ) { navigator.push(RegisterScreen()) }
                }
            }
            AuthMessage(
                message = state.message,
                onShown = { viewModel.onEvent(LoginEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
