package com.doubleclick.marktinhome.ui.user.screens.selling.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.product_add
import com.doubleclick.marktinhome.generated.resources.product_remove_chip
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * A list of short texts (sizes, keywords) as chips: type one and Add (or the keyboard's Done); tap
 * a chip to remove it. Empty and repeated entries are dropped by the ViewModel.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipsField(
    label: String,
    hint: String,
    chips: List<String>,
    enabled: Boolean,
    error: String?,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }
    val add = {
        if (text.isNotBlank()) onAdd(text)
        text = ""
    }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(hint) },
                singleLine = true,
                enabled = enabled,
                isError = error != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = add, enabled = enabled && text.isNotBlank()) {
                Text(stringResource(Res.string.product_add))
            }
        }
        if (error != null) {
            Text(error.getErrorMessage(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (chips.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                chips.forEach { chip ->
                    RemovableChip(chip, enabled = enabled, onRemove = { onRemove(chip) })
                }
            }
        }
    }
}

/** A chip that removes itself when tapped (its close icon shows that); [leading] is an optional swatch. */
@Composable
fun RemovableChip(label: String, enabled: Boolean, onRemove: () -> Unit, leading: (@Composable () -> Unit)? = null) {
    val removeDescription = stringResource(Res.string.product_remove_chip, label)
    InputChip(
        selected = false,
        onClick = onRemove,
        enabled = enabled,
        label = { Text(label) },
        leadingIcon = leading,
        trailingIcon = { Icon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.semantics { contentDescription = removeDescription }
    )
}
