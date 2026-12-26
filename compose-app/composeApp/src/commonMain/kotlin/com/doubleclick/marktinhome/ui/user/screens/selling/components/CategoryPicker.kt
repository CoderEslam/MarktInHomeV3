package com.doubleclick.marktinhome.ui.user.screens.selling.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.product_category_label
import com.doubleclick.marktinhome.generated.resources.product_subcategory_label
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/**
 * The product's category: the parent first, then one of its sub-categories (choosing another parent
 * empties the second). [error] is the text under the sub-category (`childCategoryId`).
 */
@Composable
fun CategoryPicker(
    categories: List<ParentCategory>,
    parentId: Long?,
    childId: Long?,
    enabled: Boolean,
    error: String?,
    onParent: (Long) -> Unit,
    onChild: (Long) -> Unit
) {
    val children = categories.firstOrNull { it.id == parentId }?.children.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        OptionDropdown(
            label = stringResource(Res.string.product_category_label),
            options = categories.map { it.id to it.name },
            selected = parentId,
            enabled = enabled,
            error = error?.takeIf { parentId == null },
            onSelect = { id -> id?.let(onParent) }
        )
        OptionDropdown(
            label = stringResource(Res.string.product_subcategory_label),
            options = children.map { it.id to it.name },
            selected = childId,
            enabled = enabled && children.isNotEmpty(),
            error = error?.takeIf { parentId != null },
            onSelect = { id -> id?.let(onChild) }
        )
    }
}

/** A read-only dropdown over [options] (id to name); a null id is an option too ("None"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionDropdown(
    label: String,
    options: List<Pair<Long?, String>>,
    selected: Long?,
    enabled: Boolean,
    error: String?,
    onSelect: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val shown = options.firstOrNull { it.first == selected }?.second.orEmpty()
    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { if (enabled) expanded = it }) {
        OutlinedTextField(
            value = shown,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            isError = error != null,
            supportingText = error?.let { { Text(it.getErrorMessage()) } },
            trailingIcon = { Icon(AppIcons.Expand, contentDescription = null, modifier = Modifier.rotate(if (expanded) 180f else 0f)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
        )
        ExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { expanded = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    }
                )
            }
        }
    }
}
