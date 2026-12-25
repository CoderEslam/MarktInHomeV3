package com.doubleclick.marktinhome.ui.user.screens.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.favorite_remove
import com.doubleclick.marktinhome.generated.resources.favorites_empty
import com.doubleclick.marktinhome.generated.resources.favorites_title
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.ProductCard
import com.doubleclick.marktinhome.ui.user.openProduct
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource

/** The products the signed-in user has favorited; tap one to open it, tap its heart to remove it. */
class FavoritesScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<FavoritesViewModel>()
        val state by viewModel.state.collectAsState()
        // Runs on every appearance: the first one is ignored by the ViewModel (it is loading), a
        // return from a product page reloads quietly.
        LaunchedEffect(Unit) { viewModel.onEvent(FavoritesEvent.Resume) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.favorites_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxSize()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(FavoritesEvent.Retry) }
                    )

                    !state.isLoading && state.items.isEmpty() ->
                        EmptyView(message = stringResource(Res.string.favorites_empty))

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(FavoritesEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.isLoading) {
                            AutoSkeleton(loading = state.isLoading) {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(Dimens.screenPadding),
                                    horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd),
                                    verticalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
                                ) {
                                    items(if (state.isLoading) SkeletonFavorites else state.items, key = { it.id }) { product ->
                                        val removeDescription = stringResource(Res.string.favorite_remove)
                                        Box {
                                            // The stand-ins are never clickable, whatever Glint draws.
                                            ProductCard(
                                                product,
                                                onClick = { navigator.openProduct(product.id) },
                                                enabled = !state.isLoading
                                            )
                                            IconButton(
                                                onClick = { viewModel.onEvent(FavoritesEvent.Remove(product.id)) },
                                                enabled = !state.isLoading,
                                                modifier = Modifier.align(Alignment.TopEnd)
                                            ) {
                                                Icon(
                                                    AppIcons.Favorite,
                                                    contentDescription = removeDescription,
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(FavoritesEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

private val SkeletonFavorites: List<ProductSummary> =
    List(4) { Home.Sample.topDeals[it % Home.Sample.topDeals.size].copy(id = -(it + 1).toLong()) }
