package com.doubleclick.marktinhome.ui.user.screens.orders

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.order_filter_all
import com.doubleclick.marktinhome.generated.resources.order_status_accepted
import com.doubleclick.marktinhome.generated.resources.order_status_cancelled
import com.doubleclick.marktinhome.generated.resources.order_status_pending
import com.doubleclick.marktinhome.generated.resources.order_status_unknown
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

val OrderStatus.label: StringResource
    get() = when (this) {
        OrderStatus.PENDING -> Res.string.order_status_pending
        OrderStatus.ACCEPTED -> Res.string.order_status_accepted
        OrderStatus.CANCELLED -> Res.string.order_status_cancelled
        OrderStatus.UNKNOWN -> Res.string.order_status_unknown
    }

/** The status filter chips of the seller's list: the three statuses, then "All" (null). */
/** The filter chips never offer UNKNOWN. */
val OrderFilters: List<OrderStatus?> = listOf(OrderStatus.PENDING, OrderStatus.ACCEPTED, OrderStatus.CANCELLED, null)

@Composable
fun OrderStatus?.filterLabel(): String =
    if (this == null) stringResource(Res.string.order_filter_all) else stringResource(label)

/** A small coloured pill with the status name. */
@Composable
fun OrderStatusBadge(status: OrderStatus, modifier: Modifier = Modifier, rawStatus: String = "") {
    val (container, content) = when (status) {
        OrderStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        OrderStatus.ACCEPTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        OrderStatus.CANCELLED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        OrderStatus.UNKNOWN -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = container, contentColor = content, shape = RoundedCornerShape(50), modifier = modifier) {
        Text(
            if (status == OrderStatus.UNKNOWN && rawStatus.isNotBlank()) rawStatus else stringResource(status.label),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Dimens.spaceMd, vertical = Dimens.spaceXs)
        )
    }
}

