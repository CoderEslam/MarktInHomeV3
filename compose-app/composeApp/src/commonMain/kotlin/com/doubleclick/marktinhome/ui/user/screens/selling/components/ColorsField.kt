package com.doubleclick.marktinhome.ui.user.screens.selling.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.cancel
import com.doubleclick.marktinhome.generated.resources.product_add
import com.doubleclick.marktinhome.generated.resources.product_add_color
import com.doubleclick.marktinhome.generated.resources.product_color_name
import com.doubleclick.marktinhome.generated.resources.product_color_swatch
import com.doubleclick.marktinhome.generated.resources.product_colors_label
import com.doubleclick.marktinhome.generated.resources.product_no_swatch
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/** The 12 swatches "Add color" offers (`#RRGGBB`, as the backend stores them). */
val PresetSwatches = listOf(
    "#000000", "#FFFFFF", "#9E9E9E", "#F44336", "#E91E63", "#9C27B0",
    "#3F51B5", "#2196F3", "#4CAF50", "#FFEB3B", "#FF9800", "#795548"
)

/** The product's colors as chips (tap to remove), and "Add color" with a name and a swatch. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorsField(
    colors: List<ColorOption>,
    enabled: Boolean,
    error: String?,
    onAdd: (name: String, hex: String?) -> Unit,
    onRemove: (String) -> Unit
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(stringResource(Res.string.product_colors_label), style = MaterialTheme.typography.titleSmall)
        if (colors.isNotEmpty()) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
                colors.forEach { color ->
                    RemovableChip(
                        color.name,
                        enabled = enabled,
                        onRemove = { onRemove(color.name) },
                        leading = parseSwatch(color.hex)?.let { swatch -> { SwatchDot(swatch, 16) } }
                    )
                }
            }
        }
        if (error != null) {
            Text(error.getErrorMessage(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = { adding = true }, enabled = enabled) {
            Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(Res.string.product_add_color), modifier = Modifier.padding(start = Dimens.spaceXs))
        }
    }
    if (adding) {
        AddColorDialog(
            onAdd = { name, hex ->
                adding = false
                onAdd(name, hex)
            },
            onDismiss = { adding = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddColorDialog(onAdd: (String, String?) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    // Null is "No swatch".
    var hex by rememberSaveable { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.product_add_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.product_color_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
                    PresetSwatches.forEach { swatch ->
                        val description = stringResource(Res.string.product_color_swatch, swatch)
                        Box(
                            Modifier
                                .size(48.dp)
                                .selectable(selected = hex == swatch, role = Role.RadioButton, onClick = { hex = swatch })
                                .semantics { contentDescription = description },
                            contentAlignment = Alignment.Center
                        ) {
                            SwatchDot(parseSwatch(swatch)!!, 32, selected = hex == swatch)
                        }
                    }
                }
                FilterChip(
                    selected = hex == null,
                    onClick = { hex = null },
                    label = { Text(stringResource(Res.string.product_no_swatch)) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(name, hex) }, enabled = name.isNotBlank()) {
                Text(stringResource(Res.string.product_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        }
    )
}

@Composable
private fun SwatchDot(color: Color, sizeDp: Int, selected: Boolean = false) {
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                if (selected) 3.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                CircleShape
            )
    )
}

/** `#RRGGBB` as a color; null for no swatch or anything else. */
private fun parseSwatch(hex: String?): Color? {
    val digits = hex?.removePrefix("#") ?: return null
    if (digits.length != 6) return null
    val value = digits.toLongOrNull(16) ?: return null
    return Color(0xFF000000 or value)
}
