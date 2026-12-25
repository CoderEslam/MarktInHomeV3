package com.doubleclick.marktinhome.ui.user.screens.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.model.rememberScreenModel
import org.koin.compose.getKoin
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.no_products_found
import com.doubleclick.marktinhome.generated.resources.products_title
import com.doubleclick.marktinhome.generated.resources.sort
import com.doubleclick.marktinhome.generated.resources.sort_newest
import com.doubleclick.marktinhome.generated.resources.sort_price_asc
import com.doubleclick.marktinhome.generated.resources.sort_price_desc
import com.doubleclick.marktinhome.generated.resources.sort_top_deals
import com.doubleclick.marktinhome.generated.resources.top_deals
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.components.ProductCard
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** A list with its own top bar and sort menu: search results, a brand, top deals. */
@Composable
fun Screen.ProductListScreen(
    query: ProductQuery,
    onBack: () -> Unit,
    onProduct: (Long) -> Unit
) {
    var sort by rememberSaveable(stateSaver = SortSaver) { mutableStateOf(query.sort) }
    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            title = query.query?.takeIf { it.isNotBlank() }
                ?: if (query.sort == ProductSort.TOP_DEALS) stringResource(Res.string.top_deals)
                else stringResource(Res.string.products_title),
            onBack = onBack,
            actions = { SortMenu(sort, onSelect = { sort = it }) }
        )
        ProductListContent(query, sort, onProduct, Modifier.weight(1f))
    }
}

/**
 * The paged 2-column grid for [query] with [sort] applied (the sort lives in the caller's top
 * bar and is synced into the ViewModel, which reloads from the first page when it changes).
 *
 * Hosting several ViewModels of one type: this is a [Screen] extension so the ViewModel can be
 * created with `rememberScreenModel(tag) { koin.get<T> { parametersOf(..) } }`, one per [query]
 * (a category tab has its own), all owned by the hosting screen's navigator entry. Voyager
 * 1.1.0-beta03's `koinScreenModel` has no `tag`, so this is the sanctioned way (later tasks reuse
 * it, they do not invent another).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen.ProductListContent(
    query: ProductQuery,
    sort: ProductSort,
    onProduct: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // One ViewModel per list (a category tab has its own), keyed without the sort.
    val koin = getKoin()
    val viewModel = rememberScreenModel(tag = "products:${query.copy(sort = ProductSort.NEWEST)}") {
        koin.get<ProductListViewModel> { parametersOf(query.copy(sort = sort)) }
    }
    val state by viewModel.state.collectAsState()
    LaunchedEffect(sort) { viewModel.onEvent(ProductListEvent.ChangeSort(sort)) }

    val gridState = rememberLazyGridState()
    LoadMoreWhenNearEnd(
        gridState,
        enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
    ) { viewModel.onEvent(ProductListEvent.LoadMore) }

    Box(modifier.fillMaxSize()) {
        when {
            state.error.isNotEmpty() -> ErrorView(
                message = state.error.getErrorMessage(isError = true),
                onRetry = { viewModel.onEvent(ProductListEvent.Retry) }
            )

            !state.isLoading && state.items.isEmpty() -> EmptyView(message = stringResource(Res.string.no_products_found))

            else -> PullToRefreshBox(
                isRefreshing = state.isLoading && state.items.isNotEmpty(),
                onRefresh = { viewModel.onEvent(ProductListEvent.Refresh) },
                modifier = Modifier.fillMaxSize()
            ) {
                // Loading from the first composition (the state starts loading): Glint draws the
                // skeleton only then.
                // Keyed on the skeleton state and the list: Glint only draws the skeleton when
                // loading is true from the first composition, so each switch (a new sort, a new
                // tab's ViewModel, rows arriving) composes a fresh AutoSkeleton instead of
                // flipping the old one, which would show the stand-in products as real ones.
                key(viewModel, state.showSkeleton) {
                AutoSkeleton(loading = state.showSkeleton) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Dimens.screenPadding),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd),
                        verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                    ) {
                        items(if (state.showSkeleton) SkeletonProducts else state.items, key = { it.id }) { product ->
                            // The stand-ins are never clickable, whatever Glint draws.
                            ProductCard(product, onClick = { onProduct(product.id) }, enabled = !state.showSkeleton)
                        }
                        if (!state.showSkeleton) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                PagingFooter(
                                    shown = state.items.size,
                                    total = state.total,
                                    isLoadingMore = state.isLoadingMore,
                                    loadMoreError = state.loadMoreError.getErrorMessage(isError = true)
                                        .takeIf { state.loadMoreError.isNotEmpty() }.orEmpty(),
                                    onRetry = { viewModel.onEvent(ProductListEvent.LoadMore) }
                                )
                            }
                        }
                    }
                }
                }
            }
        }
        // A refresh that failed over rows already shown.
        MessageSnackbar(
            message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
            onShown = { viewModel.onEvent(ProductListEvent.ClearMessage) },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/** The sort button of a top bar: a menu of the four orders with the current one checked. */
@Composable
fun SortMenu(sort: ProductSort, onSelect: (ProductSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val description = stringResource(Res.string.sort)
    IconButton(onClick = { open = true }) {
        Icon(AppIcons.Sort, contentDescription = description)
    }
    DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        ProductSort.entries.forEach { option ->
            DropdownMenuItem(
                text = { Text(stringResource(option.label())) },
                trailingIcon = { if (option == sort) Icon(AppIcons.Check, contentDescription = null) },
                onClick = {
                    open = false
                    onSelect(option)
                }
            )
        }
    }
}

private fun ProductSort.label() = when (this) {
    ProductSort.NEWEST -> Res.string.sort_newest
    ProductSort.TOP_DEALS -> Res.string.sort_top_deals
    ProductSort.PRICE_ASC -> Res.string.sort_price_asc
    ProductSort.PRICE_DESC -> Res.string.sort_price_desc
}

private val SortSaver = Saver<ProductSort, Int>(save = { it.ordinal }, restore = { ProductSort.entries[it] })

/** Stand-ins Glint turns into the skeleton while the first page loads. */
private val SkeletonProducts: List<ProductSummary> =
    List(6) { Home.Sample.topDeals[it % Home.Sample.topDeals.size].copy(id = -(it + 1).toLong()) }
