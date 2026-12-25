package com.doubleclick.marktinhome.ui.user.screens.product.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.catalog.Comment
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.comment_counter
import com.doubleclick.marktinhome.generated.resources.comment_hint
import com.doubleclick.marktinhome.generated.resources.comments_empty
import com.doubleclick.marktinhome.generated.resources.comments_title
import com.doubleclick.marktinhome.generated.resources.send_comment
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.components.RemoteImage
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** The comments of one product with a box to write a new one. */
class CommentsScreen(val productId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<CommentsViewModel> { parametersOf(productId) }
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingMore && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(CommentsEvent.LoadMore) }

        Column(Modifier.fillMaxSize().imePadding()) {
            AppTopBar(title = stringResource(Res.string.comments_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(CommentsEvent.Retry) }
                    )

                    !state.isLoading && state.items.isEmpty() -> Box(
                        Modifier.fillMaxSize().padding(Dimens.screenPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(Res.string.comments_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    else -> key(state.isLoading) {
                        // Loading from the first composition: Glint draws the skeleton only then.
                        AutoSkeleton(loading = state.isLoading) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(Dimens.screenPadding),
                                verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
                            ) {
                                items(if (state.isLoading) SkeletonComments else state.items, key = { it.id }) {
                                    CommentRow(it)
                                }
                                if (!state.isLoading) {
                                    item {
                                        PagingFooter(
                                            shown = state.items.size,
                                            total = state.total,
                                            isLoadingMore = state.isLoadingMore,
                                            loadMoreError = state.loadMoreError.getErrorMessage(isError = true)
                                                .takeIf { state.loadMoreError.isNotEmpty() }.orEmpty(),
                                            onRetry = { viewModel.onEvent(CommentsEvent.LoadMore) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(CommentsEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            HorizontalDivider()
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(Dimens.spaceMd),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
                ) {
                    OutlinedTextField(
                        value = state.body,
                        onValueChange = { viewModel.onEvent(CommentsEvent.BodyChanged(it)) },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(Res.string.comment_hint)) },
                        supportingText = {
                            Text(stringResource(Res.string.comment_counter, state.body.length, COMMENT_MAX_LENGTH))
                        },
                        maxLines = 4
                    )
                    val sendDescription = stringResource(Res.string.send_comment)
                    IconButton(
                        onClick = { viewModel.onEvent(CommentsEvent.Send) },
                        enabled = state.canSend && !state.isLoading
                    ) {
                        Icon(AppIcons.Send, contentDescription = sendDescription)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(comment: Comment) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
        // Decorative: the author's name is in the text next to it.
        RemoteImage(
            comment.user.imageUrl,
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm), verticalAlignment = Alignment.CenterVertically) {
                Text(comment.user.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    formatLocalDateTime(comment.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(comment.body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private val SkeletonComments: List<Comment> = List(5) {
    Comment(
        id = -(it + 1).toLong(),
        body = "A comment written by a customer about this product.",
        createdAt = "2026-01-01T10:00:00.000Z",
        user = UserRef(-1, "Customer name")
    )
}
