package com.doubleclick.marktinhome.ui.auth.forgot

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
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.email
import com.doubleclick.marktinhome.generated.resources.forgot_subtitle
import com.doubleclick.marktinhome.generated.resources.forgot_title
import com.doubleclick.marktinhome.generated.resources.send_code
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.components.AuthMessage
import com.doubleclick.marktinhome.ui.auth.components.AuthTextField
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import org.jetbrains.compose.resources.stringResource

/** Step 1: the e-mail. The code arrives by e-mail (in development it is written to the backend log). */
class ForgotPasswordScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<ForgotPasswordViewModel>()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.codeSent) {
            if (state.codeSent) {
                viewModel.onEvent(ForgotPasswordEvent.NavigationHandled)
                navigator.push(ResetPasswordScreen())
            }
        }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
                AppTopBar(title = stringResource(Res.string.forgot_title), onBack = { navigator.pop() })
                Column(
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd),
                    modifier = Modifier.padding(Dimens.screenPadding)
                ) {
                    androidx.compose.material3.Text(stringResource(Res.string.forgot_subtitle))
                    AuthTextField(
                        value = state.email,
                        onValueChange = { viewModel.onEvent(ForgotPasswordEvent.Email(it)) },
                        label = stringResource(Res.string.email),
                        error = state.fieldErrors["email"],
                        keyboardType = KeyboardType.Email
                    )
                    PrimaryButton(
                        text = stringResource(Res.string.send_code),
                        onClick = { viewModel.onEvent(ForgotPasswordEvent.SendEmail) },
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
