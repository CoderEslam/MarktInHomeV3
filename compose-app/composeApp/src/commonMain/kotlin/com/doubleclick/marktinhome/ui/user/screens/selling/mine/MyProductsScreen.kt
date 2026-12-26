package com.doubleclick.marktinhome.ui.user.screens.selling.mine

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.cancel
import com.doubleclick.marktinhome.generated.resources.my_products_empty
import com.doubleclick.marktinhome.generated.resources.my_products_title
import com.doubleclick.marktinhome.generated.resources.my_products_updated
import com.doubleclick.marktinhome.generated.resources.product_delete
import com.doubleclick.marktinhome.generated.resources.product_delete_message
import com.doubleclick.marktinhome.generated.resources.product_delete_title
import com.doubleclick.marktinhome.generated.resources.product_edit
import com.doubleclick.marktinhome.generated.resources.product_new
import com.doubleclick.marktinhome.generated.resources.product_options
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.openProduct
import com.doubleclick.marktinhome.ui.user.openProductEditor
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource

/**
 * The products the signed-in user sells: tap one to open its page, its menu edits or deletes it,
 * and "+" opens an empty editor.
 */
class MyProductsScreen : Screen {
    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<MyProductsViewModel>()
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        LaunchedEffect(state.editorProduct) {
            state.editorProduct?.let {
                viewModel.onEvent(MyProductsEvent.EditorOpened)
                navigator.openProductEditor(json().encodeToString(it))
            }
        }
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(MyProductsEvent.LoadMore) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.my_products_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(MyProductsEvent.Retry) }
                    )

                    !state.isLoading && state.items.isEmpty() -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(MyProductsEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Inside a list so the empty state can be pulled to refresh too.
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "empty") {
                                EmptyView(
                                    message = stringResource(Res.string.my_products_empty),
                                    modifier = Modifier.fillParentMaxSize()
                                )
                            }
                        }
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(MyProductsEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.showSkeleton) {
                            AutoSkeleton(loading = state.showSkeleton) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    // Room under the last row for the "+" button.
                                    contentPadding = PaddingValues(start = Dimens.screenPadding, top = Dimens.screenPadding, end = Dimens.screenPadding, bottom = 88.dp),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                                ) {
                                    items(if (state.showSkeleton) SkeletonProducts else state.items, key = { it.id }) { product ->
                                        // The stand-ins are never clickable, whatever Glint draws.
                                        MyProductRow(
                                            product,
                                            enabled = !state.showSkeleton && !state.isDeleting && !state.isOpeningEditor,
                                            onClick = { navigator.openProduct(product.id) },
                                            onEdit = { viewModel.onEvent(MyProductsEvent.Edit(product.id)) },
                                            onDelete = { viewModel.onEvent(MyProductsEvent.AskDelete(product.id)) }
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
                                                onRetry = { viewModel.onEvent(MyProductsEvent.LoadMore) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val newDescription = stringResource(Res.string.product_new)
                FloatingActionButton(
                    onClick = { navigator.openProductEditor(productJson = null) },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
                ) {
                    Icon(AppIcons.Add, contentDescription = newDescription)
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(MyProductsEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        if (state.pendingDelete != null) {
            AlertDialog(
                onDismissRequest = { viewModel.onEvent(MyProductsEvent.DismissDelete) },
                title = { Text(stringResource(Res.string.product_delete_title)) },
                text = { Text(stringResource(Res.string.product_delete_message)) },
                confirmButton = {
                    TextButton(onClick = { viewModel.onEvent(MyProductsEvent.ConfirmDelete) }, enabled = !state.isDeleting) {
                        Text(stringResource(Res.string.product_delete), color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.onEvent(MyProductsEvent.DismissDelete) }, enabled = !state.isDeleting) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
            )
        }
    }
}

/** One of my products: photo, name, price (the old one struck through), "Updated …" and its menu. */
@Composable
private fun MyProductRow(
    product: MyProduct,
    enabled: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)) {
        Row(
            Modifier.padding(Dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
        ) {
            // Decorative: the name is right next to it.
            RemoteImage(product.imageUrl, Modifier.size(72.dp).clip(RoundedCornerShape(Dimens.spaceSm)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatPrice(product.price), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    if (product.lastPrice > product.price) {
                        Text(
                            formatPrice(product.lastPrice),
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (product.updatedAt.isNotEmpty()) {
                    Text(
                        stringResource(Res.string.my_products_updated, formatLocalDateTime(product.updatedAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, enabled = enabled) {
                    Icon(AppIcons.More, contentDescription = stringResource(Res.string.product_options))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.product_edit)) },
                        leadingIcon = { Icon(AppIcons.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onEdit() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.product_delete)) },
                        leadingIcon = { Icon(AppIcons.Delete, contentDescription = null) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

private val SkeletonProducts: List<MyProduct> = List(4) {
    MyProduct(id = -(it + 1).toLong(), name = "Product name goes here", price = 99.0, updatedAt = "2026-01-01T10:00:00.000Z")
}
