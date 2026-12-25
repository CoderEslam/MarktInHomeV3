package com.doubleclick.marktinhome.ui.user.screens.chat.users

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_users_empty
import com.doubleclick.marktinhome.generated.resources.chat_users_search_hint
import com.doubleclick.marktinhome.generated.resources.chat_users_title
import com.doubleclick.marktinhome.generated.resources.clear
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.screens.chat.components.Avatar
import org.jetbrains.compose.resources.stringResource

/** Search people by name and tap one to open the chat with them. */
class ChatUsersScreen : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ChatUsersViewModel>()
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(ChatUsersEvent.LoadMore) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.chat_users_title), onBack = { navigator.pop() })
            val clearDescription = stringResource(Res.string.clear)
            OutlinedTextField(
                value = state.query,
                onValueChange = { viewModel.onEvent(ChatUsersEvent.QueryChange(it)) },
                placeholder = { Text(stringResource(Res.string.chat_users_search_hint)) },
                leadingIcon = { Icon(AppIcons.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onEvent(ChatUsersEvent.Clear) }) {
                            Icon(AppIcons.Close, contentDescription = clearDescription)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().padding(horizontal = Dimens.screenPadding).focusRequester(focus)
            )
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = Dimens.spaceSm)) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(ChatUsersEvent.Retry) }
                    )

                    state.isLoading && state.items.isEmpty() -> LoadingView()

                    !state.isLoading && state.items.isEmpty() -> EmptyView(message = stringResource(Res.string.chat_users_empty))

                    else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(state.items, key = { it.id }) { user ->
                            ChatUserRow(user, onClick = { navigator.openChat(user.id) })
                        }
                        item {
                            PagingFooter(
                                shown = state.items.size,
                                total = state.total,
                                isLoadingMore = state.isLoadingMore,
                                loadMoreError = state.loadMoreError.takeIf { it.isNotEmpty() }
                                    ?.getErrorMessage(isError = true).orEmpty(),
                                onRetry = { viewModel.onEvent(ChatUsersEvent.LoadMore) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatUserRow(user: ChatUser, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Dimens.screenPadding, vertical = Dimens.spaceSm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)
    ) {
        Avatar(imageUrl = user.imageUrl, name = user.name, online = user.online)
        Text(
            user.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
