package com.doubleclick.marktinhome.ui.user.screens.chat.conversations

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.chat.Conversation
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.conversations_empty
import com.doubleclick.marktinhome.generated.resources.messages_title
import com.doubleclick.marktinhome.generated.resources.start_chat
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.openChatUsers
import com.doubleclick.marktinhome.ui.user.screens.chat.components.ConversationRow
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource

/** My conversations, the newest first and kept live; tap one to open the chat, or start a new one. */
class ConversationsScreen : Screen {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ConversationsViewModel>()
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(ConversationsEvent.LoadMore) }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.messages_title), onBack = { navigator.pop() })
            // The stories row sits here, above the list (stage 2, Task 5).
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(ConversationsEvent.Retry) }
                    )

                    !state.isLoading && state.items.isEmpty() -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(ConversationsEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Inside a list so the empty state can be pulled to refresh too.
                        LazyColumn(Modifier.fillMaxSize()) {
                            item(key = "empty") {
                                EmptyConversations(
                                    onStartChat = { navigator.openChatUsers() },
                                    modifier = Modifier.fillParentMaxSize()
                                )
                            }
                        }
                    }

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(ConversationsEvent.Refresh) },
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
                                    items(if (state.showSkeleton) SkeletonConversations else state.items, key = { it.id }) { conversation ->
                                        // The stand-ins are never clickable, whatever Glint draws.
                                        ConversationRow(
                                            conversation,
                                            onClick = { navigator.openChat(conversation.otherUser.id) },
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
                                                onRetry = { viewModel.onEvent(ConversationsEvent.LoadMore) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val startChatDescription = stringResource(Res.string.start_chat)
                FloatingActionButton(
                    onClick = { navigator.openChatUsers() },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
                ) {
                    Icon(AppIcons.NewChat, contentDescription = startChatDescription)
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(ConversationsEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun EmptyConversations(onStartChat: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(AppIcons.Messages, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(Res.string.conversations_empty),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onStartChat) { Text(stringResource(Res.string.start_chat)) }
    }
}

/** Stand-ins for the skeleton (negative ids: never a real conversation). */
internal val SkeletonConversations: List<Conversation> = List(6) {
    Conversation(
        id = -(it + 1).toLong(),
        otherUser = ChatUser(id = -(it + 1).toLong(), name = "Person name"),
        lastMessage = Message(type = MessageType.TEXT, body = "The last message of the chat"),
        lastMessageAt = "2026-01-01T00:00:00.000Z"
    )
}
