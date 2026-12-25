package com.doubleclick.marktinhome.ui.user.screens.orders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.order_from_buyer
import com.doubleclick.marktinhome.generated.resources.order_from_seller
import com.doubleclick.marktinhome.generated.resources.order_items_count
import com.doubleclick.marktinhome.generated.resources.order_number
import com.doubleclick.marktinhome.generated.resources.order_placed_on
import com.doubleclick.marktinhome.generated.resources.total
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.components.formatPrice
import dev.glint.compose.text.RollingNumber
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One order in a list: number and status, the other party, the first item, the date and the
 * total. [showBuyer] says who the other party is (the seller's list shows the buyer, the buyer's
 * list the seller). [actions] sits under the total (the seller's Accept / Cancel).
 */
@Composable
fun OrderCard(
    order: Order,
    showBuyer: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    actions: (@Composable () -> Unit)? = null
) {
    Card(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.spaceLg), verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.order_number, order.id.toInt()),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                OrderStatusBadge(order.orderStatus, rawStatus = order.status)
            }
            val other = if (showBuyer) order.buyer.name else order.seller.name
            Text(
                stringResource(if (showBuyer) Res.string.order_from_buyer else Res.string.order_from_seller, other),
                style = MaterialTheme.typography.bodyMedium
            )
            order.items.firstOrNull()?.let { first ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
                    RemoteImage(first.imageUrl, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
                    Column(Modifier.weight(1f)) {
                        Text(first.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            pluralStringResource(Res.plurals.order_items_count, order.items.size, order.items.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                stringResource(Res.string.order_placed_on, formatLocalDateTime(order.createdAt)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(Res.string.total), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                RollingNumber(
                    order.total,
                    format = { formatPrice(it) },
                    style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface)
                )
            }
            actions?.invoke()
        }
    }
}
