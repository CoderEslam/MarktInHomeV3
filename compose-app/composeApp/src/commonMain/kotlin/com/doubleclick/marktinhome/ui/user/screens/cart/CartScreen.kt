package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.LocalTabNavigator
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back_to_home
import com.doubleclick.marktinhome.generated.resources.cart_empty
import com.doubleclick.marktinhome.generated.resources.cart_empty_hint
import com.doubleclick.marktinhome.generated.resources.cart_items_count
import com.doubleclick.marktinhome.generated.resources.cart_title
import com.doubleclick.marktinhome.generated.resources.checkout
import com.doubleclick.marktinhome.generated.resources.total
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PrimaryButton
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.openProduct
import com.doubleclick.marktinhome.ui.user.screens.cart.components.CartItemRow
import com.doubleclick.marktinhome.ui.user.tabs.HomeTab
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.text.RollingNumber
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The Cart tab's first screen: the lines, a quantity stepper per line, the rolling total and "Checkout". */
class CartScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val tabNavigator = LocalTabNavigator.current
        val viewModel = koinScreenModel<CartViewModel>()
        val state by viewModel.state.collectAsState()
        // Runs on every appearance: the first one is ignored by the ViewModel (it is loading), a
        // return from checkout or a product page reloads quietly.
        LaunchedEffect(Unit) { viewModel.onEvent(CartEvent.Resume) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.cart_title))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(CartEvent.Retry) }
                    )

                    !state.isLoading && state.cart.items.isEmpty() -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(CartEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Inside a list so the empty cart can be pulled to refresh too.
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "empty") {
                                EmptyCart(
                                    onBackToHome = { tabNavigator.current = HomeTab },
                                    modifier = Modifier.fillParentMaxSize()
                                )
                            }
                        }
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(CartEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.isLoading) {
                            AutoSkeleton(loading = state.isLoading) {
                                LazyColumn(
                                    Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(Dimens.screenPadding),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                                ) {
                                    items(
                                        if (state.isLoading) CartState.Sample.items else state.cart.items,
                                        key = { it.id }
                                    ) { item ->
                                        CartItemRow(
                                            item = item,
                                            // The stand-ins are never clickable, whatever Glint draws.
                                            enabled = !state.isLoading,
                                            busy = item.id in state.busyItemIds,
                                            onOpen = { navigator.openProduct(item.product.id) },
                                            onIncrease = { viewModel.onEvent(CartEvent.Increase(item.id)) },
                                            onDecrease = { viewModel.onEvent(CartEvent.Decrease(item.id)) },
                                            onRemove = { viewModel.onEvent(CartEvent.Remove(item.id)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(CartEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            if (state.error.isEmpty() && !state.isLoading && state.cart.items.isNotEmpty()) {
                CheckoutBar(
                    count = state.cart.count,
                    total = state.cart.total,
                    enabled = state.canCheckout,
                    onCheckout = { navigator.push(CheckoutScreen(state.cart.total)) }
                )
            }
        }
    }
}

@Composable
private fun EmptyCart(onBackToHome: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(Res.string.cart_empty), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            stringResource(Res.string.cart_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        PrimaryButton(stringResource(Res.string.back_to_home), onClick = onBackToHome, modifier = Modifier.padding(top = Dimens.spaceLg))
    }
}

@Composable
private fun CheckoutBar(count: Int, total: Double, enabled: Boolean, onCheckout: () -> Unit) {
    Surface(tonalElevation = Dimens.spaceXs) {
        Column(Modifier.fillMaxWidth().padding(Dimens.screenPadding), verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.total), style = MaterialTheme.typography.labelLarge)
                    Text(
                        pluralStringResource(Res.plurals.cart_items_count, count, count),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // The digits roll to the new total after every quantity change.
                RollingNumber(
                    total,
                    format = { formatPrice(it) },
                    style = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface)
                )
            }
            PrimaryButton(stringResource(Res.string.checkout), onClick = onCheckout, enabled = enabled)
        }
    }
}
