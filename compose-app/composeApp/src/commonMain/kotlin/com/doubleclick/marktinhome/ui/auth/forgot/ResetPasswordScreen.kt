package com.doubleclick.marktinhome.ui.auth.forgot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.code
import com.doubleclick.marktinhome.generated.resources.confirm_password
import com.doubleclick.marktinhome.generated.resources.new_password
import com.doubleclick.marktinhome.generated.resources.reset_password_action
import com.doubleclick.marktinhome.generated.resources.reset_subtitle
import com.doubleclick.marktinhome.generated.resources.reset_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.components.AuthMessage
import com.doubleclick.marktinhome.ui.auth.components.AuthTextField
import com.doubleclick.marktinhome.ui.auth.login.LoginScreen
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import org.jetbrains.compose.resources.stringResource

/** Step 2: the code and the new password; on success the stack is replaced by Login. */
class ResetPasswordScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<ForgotPasswordViewModel>()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.done) {
            if (state.done) {
                viewModel.onEvent(ForgotPasswordEvent.NavigationHandled)
                navigator.replaceAll(LoginScreen())
            }
        }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
                AppTopBar(title = stringResource(Res.string.reset_title), onBack = { navigator.pop() })
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                    modifier = Modifier.padding(Dimens.screenPadding)
                ) {
                    Text(stringResource(Res.string.reset_subtitle))
                    AuthTextField(
                        value = state.code,
                        onValueChange = { viewModel.onEvent(ForgotPasswordEvent.Code(it)) },
                        label = stringResource(Res.string.code),
                        error = state.fieldErrors["code"],
                        keyboardType = KeyboardType.Number
                    )
                    AuthTextField(
                        value = state.password,
                        onValueChange = { viewModel.onEvent(ForgotPasswordEvent.Password(it)) },
                        label = stringResource(Res.string.new_password),
                        error = state.fieldErrors["password"],
                        isPassword = true,
                        passwordVisible = state.passwordVisible,
                        onTogglePassword = { viewModel.onEvent(ForgotPasswordEvent.PasswordVisible(!state.passwordVisible)) }
                    )
                    AuthTextField(
                        value = state.confirmPassword,
                        onValueChange = { viewModel.onEvent(ForgotPasswordEvent.ConfirmPassword(it)) },
                        label = stringResource(Res.string.confirm_password),
                        isPassword = true,
                        passwordVisible = state.passwordVisible
                    )
                    PrimaryButton(
                        text = stringResource(Res.string.reset_password_action),
                        onClick = { viewModel.onEvent(ForgotPasswordEvent.ResetPassword) },
                        loading = state.isLoading
                    )
                }
            }
            AuthMessage(
                message = state.message,
                onShown = { viewModel.onEvent(ForgotPasswordEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
