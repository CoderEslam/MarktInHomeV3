package com.doubleclick.marktinhome.ui.user.screens.groups.group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.json
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.back
import com.doubleclick.marktinhome.generated.resources.group_edit
import com.doubleclick.marktinhome.generated.resources.group_gone
import com.doubleclick.marktinhome.generated.resources.group_share
import com.doubleclick.marktinhome.generated.resources.group_title
import com.doubleclick.marktinhome.generated.resources.post_new
import com.doubleclick.marktinhome.generated.resources.posts_empty
import com.doubleclick.marktinhome.shareText
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.openChat
import com.doubleclick.marktinhome.ui.user.openEditGroup
import com.doubleclick.marktinhome.ui.user.openPost
import com.doubleclick.marktinhome.ui.user.openPostEditor
import com.doubleclick.marktinhome.ui.user.screens.chat.media.ImageViewerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.media.VideoPlayerScreen
import com.doubleclick.marktinhome.ui.user.screens.groups.components.GroupHeader
import com.doubleclick.marktinhome.ui.user.screens.groups.components.PostCard
import dev.glint.compose.loading.AutoSkeleton
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** One group's page; [groupId] is the numeric id or an old Firebase key. */
class GroupScreen(val groupId: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<GroupViewModel> { parametersOf(groupId) }
        val state by viewModel.state.collectAsState()
        val group = state.group
        val shareDescription = stringResource(Res.string.group_share)
        val editDescription = stringResource(Res.string.group_edit)
        val listState = rememberLazyListState()
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMorePosts && !state.isLoadingPosts && !state.isLoadingMorePosts && state.loadMoreError.isEmpty()
        ) { viewModel.onEvent(GroupEvent.LoadMorePosts) }
        // My new post was put first: show it.
        LaunchedEffect(state.scrollToTop) {
            if (state.scrollToTop) {
                listState.animateScrollToItem(0)
                viewModel.onEvent(GroupEvent.ScrolledToTop)
            }
        }

        Column(Modifier.fillMaxSize()) {
            AppTopBar(
                title = group?.name ?: stringResource(Res.string.group_title),
                onBack = { navigator.pop() },
                actions = {
                    if (group != null && !state.gone) {
                        IconButton(
                            onClick = { shareText(group.shareUrl) },
                            enabled = group.shareUrl.isNotEmpty()
                        ) {
                            Icon(AppIcons.Share, contentDescription = shareDescription)
                        }
                        if (state.canEdit) {
                            IconButton(onClick = { navigator.openEditGroup(group.id) }) {
                                Icon(AppIcons.Edit, contentDescription = editDescription)
                            }
                        }
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.gone -> GroupGone(onBack = { navigator.pop() })

                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(GroupEvent.Retry) }
                    )

                    group == null -> LoadingView()

                    else -> PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = { viewModel.onEvent(GroupEvent.Refresh) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = Dimens.spaceXl * 3)
                        ) {
                            item(key = "header") {
                                GroupHeader(group, onOpenOwner = { navigator.openChat(it) })
                                HorizontalDivider()
                            }
                            groupFeed(
                                state = state,
                                onEvent = viewModel::onEvent,
                                onOpenPost = { navigator.openPost(it) },
                                onEditPost = { navigator.openPostEditor(group.id, json().encodeToString(it)) },
                                onOpenImage = { navigator.push(ImageViewerScreen(it)) },
                                onOpenVideo = { navigator.push(VideoPlayerScreen(it)) }
                            )
                        }
                    }
                }
                if (group != null && !state.gone) {
                    val newPostDescription = stringResource(Res.string.post_new)
                    FloatingActionButton(
                        onClick = { navigator.openPostEditor(group.id, null) },
                        modifier = Modifier.align(Alignment.BottomEnd).padding(Dimens.screenPadding)
                    ) {
                        Icon(AppIcons.NewPost, contentDescription = newPostDescription)
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(GroupEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

/**
 * The posts under the header: the skeleton on the first load (its stand-ins are never clickable), the
 * error row with Retry, "No posts yet", or the posts with the paging footer.
 */
private fun LazyListScope.groupFeed(
    state: GroupState,
    onEvent: (GroupEvent) -> Unit,
    onOpenPost: (Long) -> Unit,
    onEditPost: (Post) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenVideo: (String) -> Unit
) {
    when {
        state.showPostsSkeleton -> item(key = "skeleton") {
            // Loading from its first composition: Glint draws the skeleton only then.
            AutoSkeleton(loading = true) {
                Column {
                    SkeletonPosts.forEach { post ->
                        PostCard(
                            post,
                            onToggleLike = {},
                            onReact = {},
                            onOpenComments = {},
                            onOpenImage = {},
                            onOpenVideo = {},
                            onEdit = {},
                            onDelete = {},
                            enabled = false
                        )
                    }
                }
            }
        }

        state.postsError.isNotEmpty() -> item(key = "posts-error") {
            ErrorView(
                message = state.postsError.getErrorMessage(isError = true),
                onRetry = { onEvent(GroupEvent.RefreshPosts) },
                modifier = Modifier.heightIn(max = 240.dp)
            )
        }

        state.isLoadingPosts && state.posts.isEmpty() -> item(key = "posts-loading") {
            Box(Modifier.fillMaxWidth().padding(Dimens.spaceXl), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        state.posts.isEmpty() -> item(key = "posts-empty") {
            Text(
                stringResource(Res.string.posts_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(Dimens.spaceXl)
            )
        }

        else -> {
            items(state.posts, key = { it.id }) { post ->
                PostCard(
                    post,
                    onToggleLike = { onEvent(GroupEvent.ToggleLike(post.id)) },
                    onReact = { onEvent(GroupEvent.React(post.id, it)) },
                    onOpenComments = { onOpenPost(post.id) },
                    onOpenImage = onOpenImage,
                    onOpenVideo = onOpenVideo,
                    onEdit = { onEditPost(post) },
                    onDelete = { onEvent(GroupEvent.DeletePost(post.id)) }
                )
            }
            item(key = "footer") {
                PagingFooter(
                    shown = state.posts.size,
                    total = state.total,
                    isLoadingMore = state.isLoadingMorePosts,
                    loadMoreError = state.loadMoreError.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true).orEmpty(),
                    onRetry = { onEvent(GroupEvent.LoadMorePosts) }
                )
            }
        }
    }
}

/** Stand-ins for the skeleton (negative ids: never a real post). */
private val SkeletonPosts: List<Post> = List(3) {
    Post(
        id = -(it + 1).toLong(),
        author = UserRef(name = "Author name"),
        body = "A post's text, a line or two long, to show where the text goes.",
        createdAt = "2026-01-01 10:00",
        reactionCount = 3,
        commentCount = 2
    )
}

/** The group was deleted (404): retrying cannot help, so the only way is Back. */
@Composable
private fun GroupGone(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(Res.string.group_gone),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.back)) }
    }
}
