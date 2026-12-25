package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_delete
import com.doubleclick.marktinhome.generated.resources.chat_delete_message
import com.doubleclick.marktinhome.generated.resources.chat_delete_title
import com.doubleclick.marktinhome.generated.resources.confirm_no
import org.jetbrains.compose.resources.stringResource

/** "Delete this message?" before my message is deleted for both of us (a Material dialog). */
@Composable
fun DeleteMessageDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.chat_delete_title)) },
        text = { Text(stringResource(Res.string.chat_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.chat_delete)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.confirm_no)) }
        }
    )
}
