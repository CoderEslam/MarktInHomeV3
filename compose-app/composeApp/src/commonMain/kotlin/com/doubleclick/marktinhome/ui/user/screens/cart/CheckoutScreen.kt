package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.order.Order
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.address
import com.doubleclick.marktinhome.generated.resources.alt_phone_optional
import com.doubleclick.marktinhome.generated.resources.checkout_title
import com.doubleclick.marktinhome.generated.resources.delivery_details
import com.doubleclick.marktinhome.generated.resources.order_placed_message
import com.doubleclick.marktinhome.generated.resources.order_placed_title
import com.doubleclick.marktinhome.generated.resources.order_summary_line
import com.doubleclick.marktinhome.generated.resources.phone
import com.doubleclick.marktinhome.generated.resources.place_order
import com.doubleclick.marktinhome.generated.resources.recipient_name
import com.doubleclick.marktinhome.generated.resources.total
import com.doubleclick.marktinhome.generated.resources.view_my_orders
import com.doubleclick.marktinhome.map.LocationPicker
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.auth.components.AuthTextField
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersScreen
import dev.glint.compose.particles.confetti
import dev.glint.compose.particles.rememberConfettiState
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Delivery details and "Place order" for the cart worth [total]; on success the "Order placed" view. */
class CheckoutScreen(private val total: Double) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<CheckoutViewModel>()
        val state by viewModel.state.collectAsState()
        val confetti = rememberConfettiState()
        LaunchedEffect(state.isPlaced) {
            if (state.isPlaced) confetti.celebrate()
        }

        Box(Modifier.fillMaxSize().confetti(confetti)) {
            Column(Modifier.fillMaxSize()) {
                AppTopBar(title = stringResource(Res.string.checkout_title), onBack = { navigator.pop() })
                if (state.isPlaced) {
                    OrderPlacedView(
                        orders = state.placedOrders,
                        onViewOrders = {
                            // Back to the cart's first screen, then the orders on top of it.
                            navigator.popUntilRoot()
                            navigator.push(MyOrdersScreen())
                        }
                    )
                } else {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(Dimens.screenPadding),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(Res.string.delivery_details),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                stringResource(Res.string.total) + " " + formatPrice(total),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        AuthTextField(
                            value = state.recipientName,
                            onValueChange = { viewModel.onEvent(CheckoutEvent.RecipientName(it)) },
                            label = stringResource(Res.string.recipient_name),
                            error = state.fieldErrors["recipientName"]
                        )
                        AuthTextField(
                            value = state.phone,
                            onValueChange = { viewModel.onEvent(CheckoutEvent.Phone(it)) },
                            label = stringResource(Res.string.phone),
                            error = state.fieldErrors["phone"],
                            keyboardType = KeyboardType.Phone
                        )
                        AuthTextField(
                            value = state.altPhone,
                            onValueChange = { viewModel.onEvent(CheckoutEvent.AltPhone(it)) },
                            label = stringResource(Res.string.alt_phone_optional),
                            error = state.fieldErrors["altPhone"],
                            keyboardType = KeyboardType.Phone
                        )
                        AuthTextField(
                            value = state.address,
                            onValueChange = { viewModel.onEvent(CheckoutEvent.Address(it)) },
                            label = stringResource(Res.string.address),
                            error = state.fieldErrors["address"]
                        )
                        LocationPicker(
                            location = state.location,
                            onLocationChange = { viewModel.onEvent(CheckoutEvent.Location(it)) },
                            onMessage = { viewModel.onEvent(CheckoutEvent.Message(it)) }
                        )
                        // A 422 on the coordinates shows under the picker.
                        state.fieldErrors["latitude"]?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        PrimaryButton(
                            stringResource(Res.string.place_order),
                            onClick = { viewModel.onEvent(CheckoutEvent.PlaceOrder) },
                            enabled = !state.isPlacing,
                            loading = state.isPlacing
                        )
                    }
                }
            }
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(CheckoutEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun OrderPlacedView(orders: List<Order>, onViewOrders: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(Res.string.order_placed_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            pluralStringResource(Res.plurals.order_placed_message, orders.size, orders.size),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        orders.forEach { order ->
            Text(
                stringResource(Res.string.order_summary_line, order.id.toInt(), formatPrice(order.total)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PrimaryButton(
            stringResource(Res.string.view_my_orders),
            onClick = onViewOrders,
            modifier = Modifier.padding(top = Dimens.spaceLg)
        )
    }
}
