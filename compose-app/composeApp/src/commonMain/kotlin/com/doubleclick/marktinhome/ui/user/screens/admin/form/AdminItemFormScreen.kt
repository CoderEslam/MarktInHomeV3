package com.doubleclick.marktinhome.ui.user.screens.admin.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.image.rememberImagePicker
import com.doubleclick.marktinhome.core.navigation.SystemBackHandler
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.admin_ad_text
import com.doubleclick.marktinhome.generated.resources.admin_choose_parent
import com.doubleclick.marktinhome.generated.resources.admin_form_edit_ad
import com.doubleclick.marktinhome.generated.resources.admin_form_edit_category
import com.doubleclick.marktinhome.generated.resources.admin_form_edit_sub_category
import com.doubleclick.marktinhome.generated.resources.admin_form_edit_trademark
import com.doubleclick.marktinhome.generated.resources.admin_form_new_ad
import com.doubleclick.marktinhome.generated.resources.admin_form_new_category
import com.doubleclick.marktinhome.generated.resources.admin_form_new_sub_category
import com.doubleclick.marktinhome.generated.resources.admin_form_new_trademark
import com.doubleclick.marktinhome.generated.resources.admin_image
import com.doubleclick.marktinhome.generated.resources.admin_name
import com.doubleclick.marktinhome.generated.resources.admin_parent
import com.doubleclick.marktinhome.generated.resources.admin_sort_order
import com.doubleclick.marktinhome.generated.resources.editor_discard_message
import com.doubleclick.marktinhome.generated.resources.editor_discard_title
import com.doubleclick.marktinhome.generated.resources.post_discard
import com.doubleclick.marktinhome.generated.resources.post_keep_editing
import com.doubleclick.marktinhome.generated.resources.save
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupImageField
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * The one admin form for a category, a sub-category, a trademark or an ad. [kind] is an
 * [AdminKind] name; [itemJson] is the item being edited (null for a new one); [parentId] is the
 * parent a new sub-category starts with. Saving goes back to the list, which reloads.
 */
class AdminItemFormScreen(val kind: String, val itemJson: String?, val parentId: Long?) : Screen {

    // Its own key per copy (stored, so it survives the saved state).
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<AdminItemFormViewModel> { parametersOf(kind, itemJson, parentId) }
        val state by viewModel.state.collectAsState()
        val showMessage: (String) -> Unit = { viewModel.onEvent(AdminItemFormEvent.Message(it)) }
        val picker = rememberImagePicker(onPicked = { viewModel.onEvent(AdminItemFormEvent.PickImage(it)) }, onFailed = showMessage)
        // Saved: rotating the screen keeps the question open.
        var askDiscard by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(state.saved) {
            if (state.saved) navigator.pop()
        }

        val leave: () -> Unit = { if (state.hasDraft && !state.saved) askDiscard = true else navigator.pop() }
        SystemBackHandler(enabled = state.hasDraft && !state.saved) { leave() }

        val editing = state.itemId != null
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(titleOf(state.kind, editing)), onBack = leave)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
                ) {
                    val enabled = !state.isSaving
                    if (state.kind == AdminKind.AD) {
                        FormField(
                            value = state.text,
                            label = stringResource(Res.string.admin_ad_text),
                            error = state.fieldErrors["text"],
                            enabled = enabled,
                            minLines = 3,
                            onChange = { viewModel.onEvent(AdminItemFormEvent.TextChanged(it)) }
                        )
                    } else {
                        FormField(
                            value = state.name,
                            label = stringResource(Res.string.admin_name),
                            error = state.fieldErrors["name"],
                            enabled = enabled,
                            onChange = { viewModel.onEvent(AdminItemFormEvent.NameChanged(it)) }
                        )
                    }
                    if (state.kind == AdminKind.CATEGORY) {
                        FormField(
                            value = state.sortOrder,
                            label = stringResource(Res.string.admin_sort_order),
                            error = state.fieldErrors["sortOrder"],
                            enabled = enabled,
                            keyboardType = KeyboardType.Number,
                            onChange = { viewModel.onEvent(AdminItemFormEvent.SortOrderChanged(it)) }
                        )
                    }
                    if (state.kind == AdminKind.CHILD) {
                        ParentDropdown(
                            parents = state.parents,
                            selectedId = state.parentId,
                            error = state.fieldErrors["parentId"],
                            enabled = enabled,
                            onChoose = { viewModel.onEvent(AdminItemFormEvent.ParentChosen(it)) },
                            onReload = { viewModel.onEvent(AdminItemFormEvent.ReloadParents) }
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
                        GroupImageField(
                            label = stringResource(Res.string.admin_image),
                            picked = state.newImage,
                            url = state.imageUrl,
                            round = false,
                            onChoose = { picker.launch() },
                            onRemove = { viewModel.onEvent(AdminItemFormEvent.RemoveImage) },
                            enabled = enabled
                        )
                        state.fieldErrors["imageUrl"]?.let {
                            Text(it.getErrorMessage(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    PrimaryButton(
                        stringResource(Res.string.save),
                        onClick = { viewModel.onEvent(AdminItemFormEvent.Save) },
                        enabled = enabled,
                        loading = state.isSaving
                    )
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(AdminItemFormEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (askDiscard) {
            AlertDialog(
                onDismissRequest = { askDiscard = false },
                title = { Text(stringResource(Res.string.editor_discard_title)) },
                text = { Text(stringResource(Res.string.editor_discard_message)) },
                confirmButton = {
                    TextButton(onClick = { askDiscard = false; navigator.pop() }) { Text(stringResource(Res.string.post_discard)) }
                },
                dismissButton = {
                    TextButton(onClick = { askDiscard = false }) { Text(stringResource(Res.string.post_keep_editing)) }
                }
            )
        }
    }
}

private fun titleOf(kind: AdminKind, editing: Boolean): StringResource = when (kind) {
    AdminKind.CATEGORY -> if (editing) Res.string.admin_form_edit_category else Res.string.admin_form_new_category
    AdminKind.CHILD -> if (editing) Res.string.admin_form_edit_sub_category else Res.string.admin_form_new_sub_category
    AdminKind.TRADEMARK -> if (editing) Res.string.admin_form_edit_trademark else Res.string.admin_form_new_trademark
    AdminKind.AD -> if (editing) Res.string.admin_form_edit_ad else Res.string.admin_form_new_ad
}

/** A text field with its error under it: the app's own check (a resource key) or the server's text. */
@Composable
private fun FormField(
    value: String,
    label: String,
    error: String?,
    enabled: Boolean,
    onChange: (String) -> Unit,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val message = error?.getErrorMessage()
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = minLines == 1,
        minLines = minLines,
        enabled = enabled,
        isError = message != null,
        supportingText = message?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = keyboardType),
        shape = RoundedCornerShape(Dimens.cornerRadius),
        modifier = Modifier.fillMaxWidth().heightIn(min = if (minLines > 1) 96.dp else 0.dp)
    )
}

/** The parent of a sub-category: a button showing the chosen one that opens the list. */
@Composable
private fun ParentDropdown(
    parents: List<ParentCategory>,
    selectedId: Long?,
    error: String?,
    enabled: Boolean,
    onChoose: (Long) -> Unit,
    onReload: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val message = error?.getErrorMessage()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(stringResource(Res.string.admin_parent), style = MaterialTheme.typography.titleSmall)
        Box {
            OutlinedButton(
                // Nothing to choose from (the list failed to load): tapping asks again.
                onClick = { if (parents.isEmpty()) onReload() else open = true },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text(
                    parents.firstOrNull { it.id == selectedId }?.name ?: stringResource(Res.string.admin_choose_parent),
                    modifier = Modifier.weight(1f)
                )
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                parents.forEach { parent ->
                    DropdownMenuItem(text = { Text(parent.name) }, onClick = { open = false; onChoose(parent.id) })
                }
            }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
