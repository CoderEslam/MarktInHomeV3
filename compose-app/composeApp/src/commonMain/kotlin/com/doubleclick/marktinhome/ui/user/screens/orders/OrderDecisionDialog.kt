package com.doubleclick.marktinhome.ui.user.screens.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.accept_order
import com.doubleclick.marktinhome.generated.resources.cancel_order
import com.doubleclick.marktinhome.generated.resources.confirm_accept_message
import com.doubleclick.marktinhome.generated.resources.confirm_accept_title
import com.doubleclick.marktinhome.generated.resources.confirm_cancel_message
import com.doubleclick.marktinhome.generated.resources.confirm_cancel_title
import com.doubleclick.marktinhome.generated.resources.confirm_no
import com.doubleclick.marktinhome.generated.resources.confirm_yes
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/** The seller's "are you sure?" before Accept or Cancel (a Material dialog). */
@Composable
fun OrderDecisionDialog(
    action: OrderAction,
    isDeciding: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val accept = action == OrderAction.ACCEPT
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (accept) Res.string.confirm_accept_title else Res.string.confirm_cancel_title)) },
        text = { Text(stringResource(if (accept) Res.string.confirm_accept_message else Res.string.confirm_cancel_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeciding) { Text(stringResource(Res.string.confirm_yes)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeciding) { Text(stringResource(Res.string.confirm_no)) }
        }
    )
}

/** Cancel and Accept side by side; [enabled] is false while the order cannot be decided. */
@Composable
fun OrderDecisionButtons(
    enabled: Boolean,
    onDecide: (OrderAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
        OutlinedButton(onClick = { onDecide(OrderAction.CANCEL) }, enabled = enabled, modifier = Modifier.weight(1f)) {
            Icon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Dimens.spaceSm))
            Text(stringResource(Res.string.cancel_order))
        }
        Button(onClick = { onDecide(OrderAction.ACCEPT) }, enabled = enabled, modifier = Modifier.weight(1f)) {
            Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Dimens.spaceSm))
            Text(stringResource(Res.string.accept_order))
        }
    }
}
