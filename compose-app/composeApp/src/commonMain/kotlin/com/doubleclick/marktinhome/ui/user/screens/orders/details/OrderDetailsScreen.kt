package com.doubleclick.marktinhome.ui.user.screens.orders.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.data.json
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.address
import com.doubleclick.marktinhome.generated.resources.cart_item_color
import com.doubleclick.marktinhome.generated.resources.cart_item_size
import com.doubleclick.marktinhome.generated.resources.message_buyer
import com.doubleclick.marktinhome.generated.resources.message_seller
import com.doubleclick.marktinhome.generated.resources.order_alt_phone_line
import com.doubleclick.marktinhome.generated.resources.order_decided_on
import com.doubleclick.marktinhome.generated.resources.order_delivery_title
import com.doubleclick.marktinhome.generated.resources.order_details_title
import com.doubleclick.marktinhome.generated.resources.order_from_buyer
import com.doubleclick.marktinhome.generated.resources.order_from_seller
import com.doubleclick.marktinhome.generated.resources.order_item_line
import com.doubleclick.marktinhome.generated.resources.order_items_title
import com.doubleclick.marktinhome.generated.resources.order_location_title
import com.doubleclick.marktinhome.generated.resources.order_number
import com.doubleclick.marktinhome.generated.resources.order_phone_line
import com.doubleclick.marktinhome.generated.resources.order_placed_on
import com.doubleclick.marktinhome.generated.resources.total
import com.doubleclick.marktinhome.map.LocationPicker
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderDecisionButtons
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderDecisionDialog
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderStatusBadge
import dev.glint.compose.text.RollingNumber
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/**
 * One order, read-only. Opened from the seller's list ([asSeller]) it also offers Accept / Cancel
 * while the order is pending, and shows the delivery pin on a map when the buyer picked a location.
 */
class OrderDetailsScreen(
    // The order as JSON (there is no GET-by-id endpoint): Voyager saves screens as
    // java.io.Serializable on Android, and Order is not.
    private val orderJson: String,
    private val asSeller: Boolean
) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val order = remember(orderJson) { json().decodeFromString<Order>(orderJson) }
        val viewModel = koinScreenModel<OrderDetailsViewModel> { parametersOf(order, asSeller) }
        val state by viewModel.state.collectAsState()
        val shown = state.order

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.order_details_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(Res.string.order_number, shown.id.toInt()),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        OrderStatusBadge(shown.orderStatus, rawStatus = shown.status)
                    }
                    Text(
                        stringResource(if (asSeller) Res.string.order_from_buyer else Res.string.order_from_seller,
                            if (asSeller) shown.buyer.name else shown.seller.name)
                    )
                    // The other side of the order: the seller writes to the buyer, the buyer to the seller.
                    val otherUserId = if (asSeller) shown.buyer.id else shown.seller.id
                    if (otherUserId > 0) {
                        OutlinedButton(onClick = { navigator.openChat(otherUserId) }) {
                            Icon(AppIcons.Messages, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(if (asSeller) Res.string.message_buyer else Res.string.message_seller),
                                modifier = Modifier.padding(start = Dimens.spaceSm)
                            )
                        }
                    }
                    Text(
                        stringResource(Res.string.order_placed_on, formatLocalDateTime(shown.createdAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    shown.decidedAt?.let {
                        Text(
                            stringResource(Res.string.order_decided_on, formatLocalDateTime(it)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider()
                    Text(stringResource(Res.string.order_items_title), style = MaterialTheme.typography.titleMedium)
                    shown.items.forEach { item ->
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd), verticalAlignment = Alignment.CenterVertically) {
                            RemoteImage(item.imageUrl, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    stringResource(Res.string.order_item_line, item.quantity, formatPrice(item.unitPrice)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                item.color?.takeIf { it.isNotBlank() }?.let {
                                    Text(stringResource(Res.string.cart_item_color, it), style = MaterialTheme.typography.bodySmall)
                                }
                                item.size?.takeIf { it.isNotBlank() }?.let {
                                    Text(stringResource(Res.string.cart_item_size, it), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(formatPrice(item.lineTotal), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Res.string.total), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        RollingNumber(
                            shown.total,
                            format = { formatPrice(it) },
                            style = MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface)
                        )
                    }
                    HorizontalDivider()
                    Text(stringResource(Res.string.order_delivery_title), style = MaterialTheme.typography.titleMedium)
                    Text(shown.recipientName)
                    Text(stringResource(Res.string.order_phone_line, shown.phone))
                    shown.altPhone?.takeIf { it.isNotBlank() }?.let {
                        Text(stringResource(Res.string.order_alt_phone_line, it))
                    }
                    Text(stringResource(Res.string.address) + ": " + shown.address)
                    val latitude = shown.latitude
                    val longitude = shown.longitude
                    if (latitude != null && longitude != null) {
                        Text(stringResource(Res.string.order_location_title), style = MaterialTheme.typography.titleSmall)
                        LocationPicker(
                            location = LatLng(latitude, longitude),
                            onLocationChange = {},
                            onMessage = {},
                            readOnly = true
                        )
                    }
                    if (state.canDecide) {
                        OrderDecisionButtons(
                            enabled = !state.isDeciding,
                            onDecide = { viewModel.onEvent(OrderDetailsEvent.Decide(it)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(OrderDetailsEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        state.pendingAction?.let { action ->
            OrderDecisionDialog(
                action = action,
                isDeciding = state.isDeciding,
                onConfirm = { viewModel.onEvent(OrderDetailsEvent.ConfirmDecision) },
                onDismiss = { viewModel.onEvent(OrderDetailsEvent.DismissDecision) }
            )
        }
    }
}
