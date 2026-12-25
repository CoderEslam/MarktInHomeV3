package com.doubleclick.marktinhome.ui.user.screens.orders.incoming

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.incoming_orders_empty
import com.doubleclick.marktinhome.generated.resources.incoming_orders_title
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openOrder
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderCard
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderDecisionButtons
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderDecisionDialog
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderFilters
import com.doubleclick.marktinhome.ui.user.screens.orders.SkeletonOrders
import com.doubleclick.marktinhome.ui.user.screens.orders.filterLabel
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource

/** The orders placed with the signed-in seller: status chips, paging, Accept / Cancel with confirmation. */
class IncomingOrdersScreen : Screen {
    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey


    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<IncomingOrdersViewModel>()
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(IncomingOrdersEvent.LoadMore) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.incoming_orders_title), onBack = { navigator.pop() })
            StatusChips(state.status) { viewModel.onEvent(IncomingOrdersEvent.SelectStatus(it)) }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(IncomingOrdersEvent.Retry) }
                    )

                    !state.isLoading && state.items.isEmpty() -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(IncomingOrdersEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Inside a list so the empty state can be pulled to refresh too.
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "empty") {
                                EmptyView(
                                    message = stringResource(Res.string.incoming_orders_empty),
                                    modifier = Modifier.fillParentMaxSize()
                                )
                            }
                        }
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(IncomingOrdersEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.showSkeleton) {
                            AutoSkeleton(loading = state.showSkeleton) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(Dimens.screenPadding),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                                ) {
                                    items(if (state.showSkeleton) SkeletonOrders else state.items, key = { it.id }) { order ->
                                        // The stand-ins are never clickable, whatever Glint draws.
                                        OrderCard(
                                            order,
                                            showBuyer = true,
                                            onClick = { navigator.openOrder(order, asSeller = true) },
                                            enabled = !state.showSkeleton,
                                            actions = if (order.orderStatus == OrderStatus.PENDING) {
                                                {
                                                    OrderDecisionButtons(
                                                        enabled = !state.showSkeleton && !state.isDeciding,
                                                        onDecide = { viewModel.onEvent(IncomingOrdersEvent.Decide(order.id, it)) }
                                                    )
                                                }
                                            } else null
                                        )
                                    }
                                    if (!state.showSkeleton) {
                                        item {
                                            PagingFooter(
                                                shown = state.items.size,
                                                total = state.total,
                                                isLoadingMore = state.isLoadingMore,
                                                loadMoreError = state.loadMoreError.takeIf { it.isNotEmpty() }
                                                    ?.getErrorMessage(isError = true).orEmpty(),
                                                onRetry = { viewModel.onEvent(IncomingOrdersEvent.LoadMore) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(IncomingOrdersEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        state.pendingDecision?.let { decision ->
            OrderDecisionDialog(
                action = decision.action,
                isDeciding = state.isDeciding,
                onConfirm = { viewModel.onEvent(IncomingOrdersEvent.ConfirmDecision) },
                onDismiss = { viewModel.onEvent(IncomingOrdersEvent.DismissDecision) }
            )
        }
    }
}

@Composable
private fun StatusChips(selected: OrderStatus?, onSelect: (OrderStatus?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.screenPadding, vertical = Dimens.spaceSm),
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        OrderFilters.forEach { status ->
            FilterChip(
                selected = status == selected,
                onClick = { onSelect(status) },
                label = { Text(status.filterLabel()) }
            )
        }
    }
}
