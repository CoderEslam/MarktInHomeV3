package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.comment_more_replies
import com.doubleclick.marktinhome.generated.resources.post_comments_empty
import com.doubleclick.marktinhome.generated.resources.post_gone
import com.doubleclick.marktinhome.generated.resources.post_title
import com.doubleclick.marktinhome.generated.resources.retry
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openPostEditor
import com.doubleclick.marktinhome.ui.user.screens.chat.media.ImageViewerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.media.VideoPlayerScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.components.CommentInput
import com.doubleclick.marktinhome.ui.user.screens.groups.components.CommentRow
import com.doubleclick.marktinhome.ui.user.screens.groups.components.PostCard
import com.doubleclick.marktinhome.ui.user.screens.groups.components.ReplyRow
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** One post with its comments, [postId] being its numeric id. */
class PostScreen(val postId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<PostViewModel> { parametersOf(postId) }
        val state by viewModel.state.collectAsState()
        val post = state.post
        val listState = rememberLazyListState()
        val inputFocus = remember { FocusRequester() }
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMoreComments && !state.isLoadingComments && !state.isLoadingMoreComments && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(PostEvent.LoadMoreComments) }

        // I deleted the post: nothing is left to show.
        LaunchedEffect(state.deleted) {
            if (state.deleted) navigator.pop()
        }
        // Reply was tapped: the box is ready to type in.
        LaunchedEffect(state.replyingTo) {
            if (state.replyingTo != null) inputFocus.requestFocus()
        }

        Column(Modifier.fillMaxSize().imePadding()) {
            AppTopBar(title = stringResource(Res.string.post_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.gone -> PostGone(onBack = { navigator.pop() })

                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(PostEvent.Retry) }
                    )

                    post == null -> LoadingView()

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(PostEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = Dimens.spaceLg)
                        ) {
                            item(key = "post") {
                                PostCard(
                                    post,
                                    onToggleLike = { viewModel.onEvent(PostEvent.ToggleReaction) },
                                    onReact = { viewModel.onEvent(PostEvent.React(it)) },
                                    onOpenComments = { inputFocus.requestFocus() },
                                    onOpenImage = { navigator.push(ImageViewerScreen(it)) },
                                    onOpenVideo = { navigator.push(VideoPlayerScreen(it)) },
                                    onEdit = { navigator.openPostEditor(post.groupId, json().encodeToString(post)) },
                                    onDelete = { viewModel.onEvent(PostEvent.DeletePost) },
                                    videoFrame = true
                                )
                            }
                            comments(state, viewModel::onEvent)
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(PostEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            if (post != null && !state.gone) {
                CommentInput(
                    value = state.input,
                    replyingTo = state.replyingTo,
                    canSend = state.canSend,
                    onValueChange = { viewModel.onEvent(PostEvent.InputChanged(it)) },
                    onSend = { viewModel.onEvent(PostEvent.Send) },
                    onCancelReply = { viewModel.onEvent(PostEvent.CancelReply) },
                    focusRequester = inputFocus
                )
            }
        }
    }
}

/**
 * The comments under the post: a spinner on the first load, the error row with Retry, "No comments
 * yet", or the comments (each with its open replies) and the paging footer.
 */
private fun LazyListScope.comments(state: PostState, onEvent: (PostEvent) -> Unit) {
    when {
        state.commentsError.isNotEmpty() -> item(key = "comments-error") {
            ErrorView(
                message = state.commentsError.getErrorMessage(isError = true),
                onRetry = { onEvent(PostEvent.RefreshComments) },
                modifier = Modifier.heightIn(max = 240.dp)
            )
        }

        state.isLoadingComments && state.comments.isEmpty() -> item(key = "comments-loading") {
            Box(Modifier.fillMaxWidth().padding(Dimens.spaceXl), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        state.comments.isEmpty() -> item(key = "comments-empty") {
            Text(
                stringResource(Res.string.post_comments_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(Dimens.spaceXl)
            )
        }

        else -> {
            state.comments.forEach { comment ->
                val replies = state.replies[comment.id]
                val shown = replies?.expanded == true
                item(key = "comment-${comment.id}") {
                    CommentRow(
                        comment,
                        repliesShown = shown,
                        onLike = { onEvent(PostEvent.ToggleLike(comment.id)) },
                        onReply = { onEvent(PostEvent.ReplyTo(comment)) },
                        onToggleReplies = { onEvent(PostEvent.ToggleReplies(comment.id)) },
                        onDelete = { onEvent(PostEvent.DeleteComment(comment.id)) }
                    )
                }
                if (replies != null && shown) {
                    items(replies.items, key = { "reply-${it.id}" }) { reply ->
                        ReplyRow(
                            reply,
                            onLike = { onEvent(PostEvent.ToggleLike(reply.id)) },
                            onReply = { onEvent(PostEvent.ReplyTo(reply)) },
                            onDelete = { onEvent(PostEvent.DeleteComment(reply.id)) }
                        )
                    }
                    item(key = "replies-footer-${comment.id}") {
                        RepliesFooter(replies, onMore = { onEvent(PostEvent.LoadMoreReplies(comment.id)) })
                    }
                }
            }
            item(key = "footer") {
                PagingFooter(
                    shown = state.comments.size,
                    total = state.total,
                    isLoadingMore = state.isLoadingMoreComments,
                    loadMoreError = state.loadMoreError.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true).orEmpty(),
                    onRetry = { onEvent(PostEvent.LoadMoreComments) }
                )
            }
        }
    }
}

/** Under the open replies: a spinner while a page loads, the failure with Retry, or "View more replies". */
@Composable
private fun RepliesFooter(replies: RepliesUi, onMore: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().padding(start = Dimens.screenPadding + 44.dp, end = Dimens.screenPadding)
    when {
        replies.isLoading -> Box(modifier.padding(vertical = Dimens.spaceSm)) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }

        replies.error.isNotEmpty() -> Column(modifier) {
            Text(
                replies.error.getErrorMessage(isError = true),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onMore) { Text(stringResource(Res.string.retry)) }
        }

        replies.hasMore -> TextButton(onClick = onMore, modifier = modifier) {
            Text(stringResource(Res.string.comment_more_replies), modifier = Modifier.fillMaxWidth())
        }
    }
}

/** The post was deleted (404): retrying cannot help, so the only way is Back. */
@Composable
private fun PostGone(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(Res.string.post_gone),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
    }
}
