package com.doubleclick.marktinhome.ui.user.screens.groups.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.doubleclick.marktinhome.core.navigation.SystemBackHandler
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.create
import com.doubleclick.marktinhome.generated.resources.create_group_cover_hint
import com.doubleclick.marktinhome.generated.resources.create_group_cover_title
import com.doubleclick.marktinhome.generated.resources.create_group_photo_hint
import com.doubleclick.marktinhome.generated.resources.create_group_photo_title
import com.doubleclick.marktinhome.generated.resources.create_group_step
import com.doubleclick.marktinhome.generated.resources.create_group_title
import com.doubleclick.marktinhome.generated.resources.group_cover
import com.doubleclick.marktinhome.generated.resources.group_photo
import com.doubleclick.marktinhome.generated.resources.next
import com.doubleclick.marktinhome.generated.resources.skip
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupFormFields
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupImageField
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupScreen
import org.jetbrains.compose.resources.stringResource

/**
 * Creating a group in three steps: name and details, the group photo, the cover photo. Once it is
 * created this screen is replaced with the new group's page, so Back from there goes to the list.
 */
class CreateGroupScreen : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<CreateGroupViewModel>()
        val state by viewModel.state.collectAsState()
        val showMessage: (String) -> Unit = { viewModel.onEvent(CreateGroupEvent.Message(it)) }
        val photoPicker = rememberImagePicker(onPicked = { viewModel.onEvent(CreateGroupEvent.PickImage(it)) }, onFailed = showMessage)
        val coverPicker = rememberImagePicker(onPicked = { viewModel.onEvent(CreateGroupEvent.PickCover(it)) }, onFailed = showMessage)

        LaunchedEffect(state.createdGroupId) {
            state.createdGroupId?.let { navigator.replace(GroupScreen(it.toString())) }
        }

        // System back walks the steps like the top bar's arrow, and waits while the group is being
        // created; on step 1 it is not taken, so the screen closes as usual.
        SystemBackHandler(enabled = state.isCreating || state.step > 1) {
            if (!state.isCreating) viewModel.onEvent(CreateGroupEvent.Back)
        }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(
                    title = stringResource(Res.string.create_group_title),
                    onBack = {
                        when {
                            state.isCreating -> Unit
                            state.step > 1 -> viewModel.onEvent(CreateGroupEvent.Back)
                            else -> navigator.pop()
                        }
                    }
                )
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                ) {
                    Text(
                        stringResource(Res.string.create_group_step, state.step),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    when (state.step) {
                        1 -> {
                            GroupFormFields(
                                name = state.name,
                                details = state.details,
                                fieldErrors = state.fieldErrors,
                                onNameChange = { viewModel.onEvent(CreateGroupEvent.NameChanged(it)) },
                                onDetailsChange = { viewModel.onEvent(CreateGroupEvent.DetailsChanged(it)) }
                            )
                            PrimaryButton(stringResource(Res.string.next), onClick = { viewModel.onEvent(CreateGroupEvent.Next) })
                        }

                        2 -> {
                            StepTitle(stringResource(Res.string.create_group_photo_title), stringResource(Res.string.create_group_photo_hint))
                            GroupImageField(
                                label = stringResource(Res.string.group_photo),
                                picked = state.image,
                                url = state.imageUrl,
                                round = true,
                                onChoose = { photoPicker.launch() },
                                onRemove = null
                            )
                            PrimaryButton(
                                stringResource(Res.string.next),
                                onClick = { viewModel.onEvent(CreateGroupEvent.Next) },
                                enabled = state.image != null || state.imageUrl != null
                            )
                            SkipButton { viewModel.onEvent(CreateGroupEvent.Skip) }
                        }

                        else -> {
                            StepTitle(stringResource(Res.string.create_group_cover_title), stringResource(Res.string.create_group_cover_hint))
                            GroupImageField(
                                label = stringResource(Res.string.group_cover),
                                picked = state.cover,
                                url = state.coverUrl,
                                round = false,
                                onChoose = { coverPicker.launch() },
                                onRemove = null,
                                enabled = !state.isCreating
                            )
                            PrimaryButton(
                                stringResource(Res.string.create),
                                onClick = { viewModel.onEvent(CreateGroupEvent.Create) },
                                enabled = !state.isCreating,
                                loading = state.isCreating
                            )
                            // Skip here is "create it without a cover".
                            SkipButton(enabled = !state.isCreating) {
                                viewModel.onEvent(CreateGroupEvent.Skip)
                                viewModel.onEvent(CreateGroupEvent.Create)
                            }
                        }
                    }
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(CreateGroupEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun StepTitle(title: String, hint: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SkipButton(enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.skip))
    }
}
