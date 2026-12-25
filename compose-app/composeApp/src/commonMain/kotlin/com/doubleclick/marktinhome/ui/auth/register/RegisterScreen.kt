package com.doubleclick.marktinhome.ui.auth.register

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.doubleclick.marktinhome.core.session.routeAfterLogin
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.confirm_password
import com.doubleclick.marktinhome.generated.resources.email
import com.doubleclick.marktinhome.generated.resources.have_account_prompt
import com.doubleclick.marktinhome.generated.resources.name
import com.doubleclick.marktinhome.generated.resources.password
import com.doubleclick.marktinhome.generated.resources.phone_optional
import com.doubleclick.marktinhome.generated.resources.register_subtitle
import com.doubleclick.marktinhome.generated.resources.register_title
import com.doubleclick.marktinhome.generated.resources.sign_in
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.components.AuthFooterLink
import com.doubleclick.marktinhome.ui.auth.components.AuthHeader
import com.doubleclick.marktinhome.ui.auth.components.AuthMessage
import com.doubleclick.marktinhome.ui.auth.components.AuthTextField
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import org.jetbrains.compose.resources.stringResource

class RegisterScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<RegisterViewModel>()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.loggedIn) {
            if (state.loggedIn) {
                viewModel.onEvent(RegisterEvent.NavigationHandled)
                routeAfterLogin(navigator)
            }
        }

        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            ) {
                AuthHeader(
                    title = stringResource(Res.string.register_title),
                    subtitle = stringResource(Res.string.register_subtitle)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
                    modifier = Modifier.padding(Dimens.screenPadding)
                ) {
                    AuthTextField(
                        value = state.name,
                        onValueChange = { viewModel.onEvent(RegisterEvent.Name(it)) },
                        label = stringResource(Res.string.name),
                        error = state.fieldErrors["name"]
                    )
                    AuthTextField(
                        value = state.email,
                        onValueChange = { viewModel.onEvent(RegisterEvent.Email(it)) },
                        label = stringResource(Res.string.email),
                        error = state.fieldErrors["email"],
                        keyboardType = KeyboardType.Email
                    )
                    AuthTextField(
                        value = state.phone,
                        onValueChange = { viewModel.onEvent(RegisterEvent.Phone(it)) },
                        label = stringResource(Res.string.phone_optional),
                        error = state.fieldErrors["phone"],
                        keyboardType = KeyboardType.Phone
                    )
                    AuthTextField(
                        value = state.password,
                        onValueChange = { viewModel.onEvent(RegisterEvent.Password(it)) },
                        label = stringResource(Res.string.password),
                        error = state.fieldErrors["password"],
                        isPassword = true,
                        passwordVisible = state.passwordVisible,
                        onTogglePassword = { viewModel.onEvent(RegisterEvent.PasswordVisible(!state.passwordVisible)) }
                    )
                    AuthTextField(
                        value = state.confirmPassword,
                        onValueChange = { viewModel.onEvent(RegisterEvent.ConfirmPassword(it)) },
                        label = stringResource(Res.string.confirm_password),
                        isPassword = true,
                        passwordVisible = state.passwordVisible
                    )
                    PrimaryButton(
                        text = stringResource(Res.string.register_title),
                        onClick = { viewModel.onEvent(RegisterEvent.Register) },
                        loading = state.isLoading
                    )
                    AuthFooterLink(
                        prompt = stringResource(Res.string.have_account_prompt),
                        action = stringResource(Res.string.sign_in)
                    ) { navigator.pop() }
                }
            }
            AuthMessage(
                message = state.message,
                onShown = { viewModel.onEvent(RegisterEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
