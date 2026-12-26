package com.doubleclick.marktinhome.ui.user.screens.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.admin_add_sub_category
import com.doubleclick.marktinhome.generated.resources.admin_delete
import com.doubleclick.marktinhome.generated.resources.admin_edit
import com.doubleclick.marktinhome.generated.resources.admin_row_options
import com.doubleclick.marktinhome.generated.resources.cancel
import com.doubleclick.marktinhome.theme.AppIcons
import org.jetbrains.compose.resources.stringResource

/** A row's "more" button: Edit, Delete and, for a parent category, "Add sub-category". */
@Composable
fun AdminRowMenu(
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onAddChild: (() -> Unit)? = null
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(AppIcons.More, contentDescription = stringResource(Res.string.admin_row_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.admin_edit)) },
                leadingIcon = { Icon(AppIcons.Edit, contentDescription = null) },
                onClick = { open = false; onEdit() }
            )
            if (onAddChild != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.admin_add_sub_category)) },
                    leadingIcon = { Icon(AppIcons.Add, contentDescription = null) },
                    onClick = { open = false; onAddChild() }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(Res.string.admin_delete)) },
                leadingIcon = { Icon(AppIcons.Delete, contentDescription = null) },
                onClick = { open = false; onDelete() }
            )
        }
    }
}

/** "Delete this …?": deletes only on the red button. */
@Composable
fun AdminDeleteDialog(title: String, message: String, isDeleting: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                Text(stringResource(Res.string.admin_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) { Text(stringResource(Res.string.cancel)) }
        }
    )
}
