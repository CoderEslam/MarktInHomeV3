package com.doubleclick.marktinhome.ui.user.screens.profile.editProfile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.address
import com.doubleclick.marktinhome.generated.resources.edit_profile_title
import com.doubleclick.marktinhome.generated.resources.name
import com.doubleclick.marktinhome.generated.resources.phone
import com.doubleclick.marktinhome.generated.resources.save
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.AuthTextField
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import org.jetbrains.compose.resources.stringResource

/** Name, phone and address of the account; saving goes back to the profile. */
class EditProfileScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<EditProfileViewModel>()
        val state by viewModel.state.collectAsState()

        LaunchedEffect(state.saved) {
            if (state.saved) navigator.pop()
        }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(Res.string.edit_profile_title), onBack = { navigator.pop() })
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                ) {
                    AuthTextField(
                        value = state.name,
                        onValueChange = { viewModel.onEvent(EditProfileEvent.Name(it)) },
                        label = stringResource(Res.string.name),
                        error = state.fieldErrors["name"]
                    )
                    AuthTextField(
                        value = state.phone,
                        onValueChange = { viewModel.onEvent(EditProfileEvent.Phone(it)) },
                        label = stringResource(Res.string.phone),
                        error = state.fieldErrors["phone"],
                        keyboardType = KeyboardType.Phone
                    )
                    AuthTextField(
                        value = state.address,
                        onValueChange = { viewModel.onEvent(EditProfileEvent.Address(it)) },
                        label = stringResource(Res.string.address),
                        error = state.fieldErrors["address"]
                    )
                    PrimaryButton(
                        stringResource(Res.string.save),
                        onClick = { viewModel.onEvent(EditProfileEvent.Save) },
                        enabled = !state.isSaving,
                        loading = state.isSaving
                    )
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(EditProfileEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
