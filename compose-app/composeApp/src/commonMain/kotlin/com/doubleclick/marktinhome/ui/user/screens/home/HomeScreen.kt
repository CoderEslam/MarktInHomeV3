package com.doubleclick.marktinhome.ui.user.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinNavigatorScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.messages_title
import com.doubleclick.marktinhome.generated.resources.open_categories
import com.doubleclick.marktinhome.generated.resources.recent_searches
import com.doubleclick.marktinhome.generated.resources.top_deals
import com.doubleclick.marktinhome.generated.resources.trademarks
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.user.LocalOpenDrawer
import com.doubleclick.marktinhome.ui.user.openCategory
import com.doubleclick.marktinhome.ui.user.openConversations
import com.doubleclick.marktinhome.ui.user.openProduct
import com.doubleclick.marktinhome.ui.user.openProducts
import com.doubleclick.marktinhome.ui.user.openSearch
import com.doubleclick.marktinhome.ui.user.openTopDeals
import com.doubleclick.marktinhome.ui.user.openTrademark
import com.doubleclick.marktinhome.ui.user.screens.chat.rememberUnreadConversationCount
import com.doubleclick.marktinhome.ui.user.screens.home.components.AdSlider
import com.doubleclick.marktinhome.ui.user.screens.home.components.CategoryRow
import com.doubleclick.marktinhome.ui.user.screens.home.components.HomeSearchBar
import com.doubleclick.marktinhome.ui.user.screens.home.components.ProductRow
import com.doubleclick.marktinhome.ui.components.RecentSearchRow
import com.doubleclick.marktinhome.ui.user.screens.home.components.SectionHeader
import com.doubleclick.marktinhome.ui.user.screens.home.components.TrademarkRow
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.surface.behindGlass
import dev.glint.compose.surface.rememberGlassState
import org.jetbrains.compose.resources.stringResource

class HomeScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = navigator.koinNavigatorScreenModel<HomeViewModel>()
        val state by viewModel.state.collectAsState()
        // Conversations with unread messages, on the messages button; loads each time Home is shown.
        val unreadConversations = rememberUnreadConversationCount()

        Box(Modifier.fillMaxSize()) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.onEvent(HomeEvent.Refresh) },
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.error.isNotEmpty()) {
                    // Scrollable so pull to refresh also works on the error, but as tall as the screen
                    // so the message stays centered.
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        ErrorView(
                            message = state.error.getErrorMessage(isError = true),
                            onRetry = { viewModel.onEvent(HomeEvent.Retry) },
                            modifier = Modifier.height(maxHeight).verticalScroll(rememberScrollState())
                        )
                    }
                    // The search bar (and its menu button) is part of the content that failed to load.
                    val menuDescription = stringResource(Res.string.open_categories)
                    IconButton(
                        onClick = LocalOpenDrawer.current,
                        modifier = Modifier.align(Alignment.TopStart).padding(Dimens.spaceSm)
                    ) { Icon(AppIcons.OpenNavigation, contentDescription = menuDescription) }
                    // Messages do not depend on the home: they stay reachable.
                    val messagesDescription = stringResource(Res.string.messages_title)
                    IconButton(
                        onClick = { navigator.openConversations() },
                        modifier = Modifier.align(Alignment.TopEnd).padding(Dimens.spaceSm)
                    ) { Icon(AppIcons.Messages, contentDescription = messagesDescription) }
                } else {
                    AutoSkeleton(loading = state.isLoading) {
                        HomeContent(
                            state.home ?: Home.Sample,
                            navigator,
                            enabled = !state.isLoading,
                            unreadConversations = unreadConversations
                        )
                    }
                }
            }
            // A refresh that failed over content already shown.
            MessageSnackbar(
                message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                onShown = { viewModel.onEvent(HomeEvent.Message("")) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun HomeContent(home: Home, navigator: Navigator, enabled: Boolean, unreadConversations: Int) {
    val glass = rememberGlassState()
    val openDrawer = LocalOpenDrawer.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
    ) {
        Box {
            // The glass search bar is a sibling above the slider it refracts, not a child of it.
            AdSlider(home.ads, Modifier.behindGlass(glass))
            HomeSearchBar(
                glass = glass,
                unreadConversations = unreadConversations,
                onMenu = openDrawer,
                onSearch = { if (enabled) navigator.openSearch() },
                onMessages = { if (enabled) navigator.openConversations() },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
        CategoryRow(home.categories, onCategory = { navigator.openCategory(it) }, enabled = enabled)
        SectionHeader(stringResource(Res.string.top_deals), enabled = enabled, onSeeAll = { navigator.openTopDeals() })
        ProductRow(home.topDeals, onProduct = { navigator.openProduct(it) }, enabled = enabled)
        if (home.recentSearches.isNotEmpty()) {
            SectionHeader(stringResource(Res.string.recent_searches))
            RecentSearchRow(home.recentSearches, onSearch = { navigator.openProducts(ProductQuery(query = it)) }, enabled = enabled)
        }
        if (home.trademarks.isNotEmpty()) {
            SectionHeader(stringResource(Res.string.trademarks))
            TrademarkRow(home.trademarks, onTrademark = { navigator.openTrademark(it) }, enabled = enabled)
        }
        home.sections.forEach { section ->
            SectionHeader(section.category.name, enabled = enabled, onSeeAll = { navigator.openCategory(section.category.id) })
            ProductRow(section.products, onProduct = { navigator.openProduct(it) }, enabled = enabled)
        }
        Box(Modifier.padding(bottom = Dimens.spaceLg))
    }
}
