package com.doubleclick.marktinhome.ui.user.screens.groups.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.group.GroupSummary
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.clear
import com.doubleclick.marktinhome.generated.resources.groups_create
import com.doubleclick.marktinhome.generated.resources.groups_create_first
import com.doubleclick.marktinhome.generated.resources.groups_empty
import com.doubleclick.marktinhome.generated.resources.groups_no_match
import com.doubleclick.marktinhome.generated.resources.groups_search_hint
import com.doubleclick.marktinhome.generated.resources.groups_title
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openCreateGroup
import com.doubleclick.marktinhome.ui.user.openGroup
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupRow
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource

/** The Groups tab: every group, searched by name; tap one to open it, or create a new one. */
class GroupsScreen : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<GroupsViewModel>()
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(GroupsEvent.LoadMore) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.groups_title))
            val clearDescription = stringResource(Res.string.clear)
            OutlinedTextField(
                value = state.query,
                onValueChange = { viewModel.onEvent(GroupsEvent.QueryChanged(it)) },
                placeholder = { Text(stringResource(Res.string.groups_search_hint)) },
                leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onEvent(GroupsEvent.QueryChanged("")) }) {
                            Icon(AppIcons.Close, contentDescription = clearDescription)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding)
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = Dimens.spaceSm)) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(GroupsEvent.Retry) }
                    )

                    // A search after the first load: the skeleton is for the first load only.
                    state.isLoading && state.items.isEmpty() && !state.showSkeleton -> LoadingView()

                    !state.isLoading && state.items.isEmpty() -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(GroupsEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Inside a list so the empty state can be pulled to refresh too.
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "empty") {
                                if (state.query.isBlank()) {
                                    EmptyGroups(
                                        onCreate = { navigator.openCreateGroup() },
                                        modifier = Modifier.fillParentMaxSize()
                                    )
                                } else {
                                    EmptyView(
                                        message = stringResource(Res.string.groups_no_match),
                                        modifier = Modifier.fillParentMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(GroupsEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.showSkeleton) {
                            AutoSkeleton(loading = state.showSkeleton) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = Dimens.spaceXl * 3)
                                ) {
                                    items(if (state.showSkeleton) SkeletonGroups else state.items, key = { it.id }) { group ->
                                        // The stand-ins are never clickable, whatever Glint draws.
                                        GroupRow(
                                            group,
                                            onClick = { navigator.openGroup(group.id.toString()) },
                                            enabled = !state.showSkeleton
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
                                                onRetry = { viewModel.onEvent(GroupsEvent.LoadMore) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val createDescription = stringResource(Res.string.groups_create)
                FloatingActionButton(
                    onClick = { navigator.openCreateGroup() },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
                ) {
                    Icon(AppIcons.NewGroup, contentDescription = createDescription)
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(GroupsEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun EmptyGroups(onCreate: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(AppIcons.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(Res.string.groups_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onCreate) { Text(stringResource(Res.string.groups_create_first)) }
    }
}

/** Stand-ins for the skeleton (negative ids: never a real group). */
internal val SkeletonGroups: List<GroupSummary> = List(6) {
    GroupSummary(id = -(it + 1).toLong(), name = "Group name", postCount = 10)
}
