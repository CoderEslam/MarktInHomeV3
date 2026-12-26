package com.doubleclick.marktinhome.ui.user.screens.selling.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.core.image.rememberImagesPicker
import com.doubleclick.marktinhome.core.navigation.SystemBackHandler
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.editor_discard_message
import com.doubleclick.marktinhome.generated.resources.editor_discard_title
import com.doubleclick.marktinhome.generated.resources.post_discard
import com.doubleclick.marktinhome.generated.resources.post_keep_editing
import com.doubleclick.marktinhome.generated.resources.product_condition_label
import com.doubleclick.marktinhome.generated.resources.product_condition_new
import com.doubleclick.marktinhome.generated.resources.product_condition_used
import com.doubleclick.marktinhome.generated.resources.product_editor_edit_title
import com.doubleclick.marktinhome.generated.resources.product_editor_new_title
import com.doubleclick.marktinhome.generated.resources.product_keyword_hint
import com.doubleclick.marktinhome.generated.resources.product_keywords_label
import com.doubleclick.marktinhome.generated.resources.product_last_price_hint
import com.doubleclick.marktinhome.generated.resources.product_last_price_label
import com.doubleclick.marktinhome.generated.resources.product_name_label
import com.doubleclick.marktinhome.generated.resources.product_price_label
import com.doubleclick.marktinhome.generated.resources.product_saving
import com.doubleclick.marktinhome.generated.resources.product_size_hint
import com.doubleclick.marktinhome.generated.resources.product_sizes_label
import com.doubleclick.marktinhome.generated.resources.product_trademark_label
import com.doubleclick.marktinhome.generated.resources.product_trademark_none
import com.doubleclick.marktinhome.generated.resources.product_uploading
import com.doubleclick.marktinhome.generated.resources.save
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.user.screens.selling.components.CategoryPicker
import com.doubleclick.marktinhome.ui.user.screens.selling.components.ChipsField
import com.doubleclick.marktinhome.ui.user.screens.selling.components.ColorsField
import com.doubleclick.marktinhome.ui.user.screens.selling.components.DescriptionEditor
import com.doubleclick.marktinhome.ui.user.screens.selling.components.EditorPhotos
import com.doubleclick.marktinhome.ui.user.screens.selling.components.OptionDropdown
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * Creating a product, or editing one: [productJson] is the product being edited, as JSON (Voyager
 * saves screens as java.io.Serializable on Android, and ProductDetail is not), null for a new one.
 * Once saved the editor closes; My products and the product's page show the change.
 */
class ProductEditorScreen(private val productJson: String?) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val product = remember(productJson) { productJson?.let { json().decodeFromString<ProductDetail>(it) } }
        val viewModel = koinScreenModel<ProductEditorViewModel> { parametersOf(product) }
        val state by viewModel.state.collectAsState()
        val onEvent = viewModel::onEvent
        val photosPicker = rememberImagesPicker(
            maxCount = state.photosLeft,
            onPicked = { onEvent(ProductEditorEvent.AddPhotos(it)) },
            onFailed = { onEvent(ProductEditorEvent.Message(it)) }
        )
        // Saved: rotating the screen keeps the question open.
        var askDiscard by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(state.savedProductId) {
            if (state.savedProductId != null) navigator.pop()
        }
        // Deleted meanwhile: "This product is no longer for sale." shows, then the editor closes.
        LaunchedEffect(state.isGone, state.message) {
            if (state.isGone && state.message.isEmpty()) navigator.pop()
        }

        // A draft, or photos still uploading, ask first; once the request is out it goes on by itself.
        val leave: () -> Unit = {
            if (state.hasDraft || (state.isSaving && !state.requestSent)) askDiscard = true else navigator.pop()
        }
        SystemBackHandler(enabled = state.isSaving || state.hasDraft) { leave() }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(
                    title = stringResource(if (state.isEditing) Res.string.product_editor_edit_title else Res.string.product_editor_new_title),
                    onBack = { leave() }
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.optionsError.isNotEmpty() -> ErrorView(
                            message = state.optionsError.getErrorMessage(isError = true),
                            onRetry = { onEvent(ProductEditorEvent.RetryOptions) }
                        )
                        state.isLoadingOptions && state.categories.isEmpty() -> LoadingView()
                        else -> EditorForm(
                            state = state,
                            onEvent = onEvent,
                            onAddPhotos = { photosPicker.launch() },
                            originalDescription = state.original.descriptionHtml
                        )
                    }
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { onEvent(ProductEditorEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        if (askDiscard) {
            DiscardChangesDialog(
                onDiscard = {
                    askDiscard = false
                    onEvent(ProductEditorEvent.Discard)
                    navigator.pop()
                },
                onDismiss = { askDiscard = false }
            )
        }
    }
}

@Composable
private fun EditorForm(
    state: ProductEditorState,
    onEvent: (ProductEditorEvent) -> Unit,
    onAddPhotos: () -> Unit,
    originalDescription: String
) {
    val enabled = !state.isSaving
    val errors = state.fieldErrors
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
    ) {
        EditorPhotos(
            photos = state.photos,
            canAdd = state.canAddPhotos,
            enabled = enabled,
            error = errors["images"],
            onAdd = onAddPhotos,
            onRemove = { onEvent(ProductEditorEvent.RemovePhoto(it)) },
            onMoveLeft = { onEvent(ProductEditorEvent.MovePhotoLeft(it)) }
        )
        FormField(
            value = state.name,
            label = stringResource(Res.string.product_name_label),
            error = errors["name"],
            enabled = enabled,
            onChange = { onEvent(ProductEditorEvent.NameChanged(it)) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            FormField(
                value = state.price,
                label = stringResource(Res.string.product_price_label),
                error = errors["price"],
                enabled = enabled,
                keyboardType = KeyboardType.Decimal,
                onChange = { onEvent(ProductEditorEvent.PriceChanged(it)) },
                modifier = Modifier.weight(1f)
            )
            FormField(
                value = state.lastPrice,
                label = stringResource(Res.string.product_last_price_label),
                error = errors["lastPrice"],
                enabled = enabled,
                keyboardType = KeyboardType.Decimal,
                hint = stringResource(Res.string.product_last_price_hint),
                onChange = { onEvent(ProductEditorEvent.LastPriceChanged(it)) },
                modifier = Modifier.weight(1f)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            Text(stringResource(Res.string.product_condition_label), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                listOf(
                    PRODUCT_CONDITION_NEW to stringResource(Res.string.product_condition_new),
                    PRODUCT_CONDITION_USED to stringResource(Res.string.product_condition_used)
                ).forEach { (condition, label) ->
                    FilterChip(
                        selected = state.condition == condition,
                        onClick = { onEvent(ProductEditorEvent.ConditionChanged(condition)) },
                        enabled = enabled,
                        label = { Text(label) }
                    )
                }
            }
            errors["condition"]?.let {
                Text(it.getErrorMessage(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
        CategoryPicker(
            categories = state.categories,
            parentId = state.parentCategoryId,
            childId = state.childCategoryId,
            enabled = enabled,
            error = errors["childCategoryId"],
            onParent = { onEvent(ProductEditorEvent.SelectParentCategory(it)) },
            onChild = { onEvent(ProductEditorEvent.SelectChildCategory(it)) }
        )
        OptionDropdown(
            label = stringResource(Res.string.product_trademark_label),
            options = listOf<Pair<Long?, String>>(null to stringResource(Res.string.product_trademark_none)) +
                    state.trademarks.map { it.id to it.name },
            selected = state.trademarkId,
            enabled = enabled,
            error = errors["trademarkId"],
            onSelect = { onEvent(ProductEditorEvent.SelectTrademark(it)) }
        )
        ColorsField(
            colors = state.colors,
            enabled = enabled,
            error = errors["colors"],
            onAdd = { name, hex -> onEvent(ProductEditorEvent.AddColor(name, hex)) },
            onRemove = { onEvent(ProductEditorEvent.RemoveColor(it)) }
        )
        ChipsField(
            label = stringResource(Res.string.product_sizes_label),
            hint = stringResource(Res.string.product_size_hint),
            chips = state.sizes,
            enabled = enabled,
            error = errors["sizes"],
            onAdd = { onEvent(ProductEditorEvent.AddSize(it)) },
            onRemove = { onEvent(ProductEditorEvent.RemoveSize(it)) }
        )
        ChipsField(
            label = stringResource(Res.string.product_keywords_label),
            hint = stringResource(Res.string.product_keyword_hint),
            chips = state.keywords,
            enabled = enabled,
            error = errors["keywords"],
            onAdd = { onEvent(ProductEditorEvent.AddKeyword(it)) },
            onRemove = { onEvent(ProductEditorEvent.RemoveKeyword(it)) }
        )
        DescriptionEditor(
            html = state.descriptionHtml,
            originalHtml = originalDescription,
            enabled = enabled,
            error = errors["descriptionHtml"],
            onChange = { onEvent(ProductEditorEvent.DescriptionChanged(it)) }
        )
        if (state.isSaving) {
            Text(
                if (state.isUploading) stringResource(Res.string.product_uploading, state.uploaded + 1, state.toUpload)
                else stringResource(Res.string.product_saving),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // PrimaryButton carries Glint's pressScale.
        PrimaryButton(
            stringResource(Res.string.save),
            onClick = { onEvent(ProductEditorEvent.Save) },
            enabled = enabled,
            loading = state.isSaving
        )
    }
}

@Composable
private fun FormField(
    value: String,
    label: String,
    error: String?,
    enabled: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    keyboardType: KeyboardType = KeyboardType.Text,
    hint: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = error != null,
        supportingText = (error?.getErrorMessage() ?: hint)?.let { { Text(it) } },
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier
    )
}

/** "Discard changes?" when leaving with a draft, or while the photos are still uploading. */
@Composable
private fun DiscardChangesDialog(onDiscard: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.editor_discard_title)) },
        text = { Text(stringResource(Res.string.editor_discard_message)) },
        confirmButton = {
            TextButton(onClick = onDiscard) { Text(stringResource(Res.string.post_discard)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.post_keep_editing)) }
        }
    )
}
