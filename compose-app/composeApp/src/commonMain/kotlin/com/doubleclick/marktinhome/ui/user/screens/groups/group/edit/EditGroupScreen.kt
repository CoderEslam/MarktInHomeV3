package com.doubleclick.marktinhome.ui.user.screens.groups.group.edit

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
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.image.rememberImagePicker
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.edit_group_title
import com.doubleclick.marktinhome.generated.resources.group_cover
import com.doubleclick.marktinhome.generated.resources.group_photo
import com.doubleclick.marktinhome.generated.resources.save
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupFormFields
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupImageField
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** The owner edits group [groupId]: name, details, photo and cover; saving goes back to its page. */
class EditGroupScreen(val groupId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<EditGroupViewModel> { parametersOf(groupId) }
        val state by viewModel.state.collectAsState()
        val showMessage: (String) -> Unit = { viewModel.onEvent(EditGroupEvent.Message(it)) }
        val photoPicker = rememberImagePicker(onPicked = { viewModel.onEvent(EditGroupEvent.PickImage(it)) }, onFailed = showMessage)
        val coverPicker = rememberImagePicker(onPicked = { viewModel.onEvent(EditGroupEvent.PickCover(it)) }, onFailed = showMessage)

        // The group page follows the saved group through GroupUpdates.
        LaunchedEffect(state.saved) {
            if (state.saved) navigator.pop()
        }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(Res.string.edit_group_title), onBack = { navigator.pop() })
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.error.isNotEmpty() -> ErrorView(
                            message = state.error.getErrorMessage(isError = true),
                            onRetry = { viewModel.onEvent(EditGroupEvent.Retry) }
                        )

                        state.isLoading -> LoadingView()

                        else -> Column(
                            Modifier
                                .fillMaxSize()
                                .imePadding()
                                .verticalScroll(rememberScrollState())
                                .padding(Dimens.screenPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
                        ) {
                            GroupFormFields(
                                name = state.name,
                                details = state.details,
                                fieldErrors = state.fieldErrors,
                                onNameChange = { viewModel.onEvent(EditGroupEvent.NameChanged(it)) },
                                onDetailsChange = { viewModel.onEvent(EditGroupEvent.DetailsChanged(it)) },
                                enabled = !state.isSaving
                            )
                            GroupImageField(
                                label = stringResource(Res.string.group_photo),
                                picked = state.newImage,
                                url = state.imageUrl,
                                round = true,
                                onChoose = { photoPicker.launch() },
                                onRemove = { viewModel.onEvent(EditGroupEvent.RemoveImage) },
                                enabled = !state.isSaving
                            )
                            GroupImageField(
                                label = stringResource(Res.string.group_cover),
                                picked = state.newCover,
                                url = state.coverUrl,
                                round = false,
                                onChoose = { coverPicker.launch() },
                                onRemove = { viewModel.onEvent(EditGroupEvent.RemoveCover) },
                                enabled = !state.isSaving
                            )
                            PrimaryButton(
                                stringResource(Res.string.save),
                                onClick = { viewModel.onEvent(EditGroupEvent.Save) },
                                enabled = !state.isSaving,
                                loading = state.isSaving
                            )
                        }
                    }
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(EditGroupEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
