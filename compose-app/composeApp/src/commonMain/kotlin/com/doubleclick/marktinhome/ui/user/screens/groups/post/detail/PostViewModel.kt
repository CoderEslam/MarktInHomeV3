package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.POST_GONE_KEY
import com.doubleclick.marktinhome.ui.user.screens.groups.PostActions
import kotlinx.coroutines.launch

/**
 * One post's page for [postId]: the post (its reaction and delete through [PostActions], as in the
 * feed), then its comments and replies (see [PostComments]).
 *
 * The group's feed hears about what changes here through [GroupUpdates]: a changed reaction or
 * comment count as `PostChanged` (its row follows, if shown), a deleted post as `PostGone`. From the
 * post editor it takes an edited post's text and media (the counts stay this page's).
 */
class PostViewModel(
    private val groupUseCase: GroupUseCase,
    private val postId: Long
) : BaseViewModel<PostState, PostEvent>(PostState()) {

    private var loading = false

    private val postActions = PostActions(
        scope = screenModelScope,
        groupUseCase = groupUseCase,
        find = { id -> currentState.post?.takeIf { it.id == id } },
        change = { _, transform -> changePost(transform) },
        // Deleted by me (closes the page), or gone: then POST_GONE_KEY follows at once.
        remove = { id ->
            updateState { it.copy(deleted = true) }
            GroupUpdates.postGone(id)
        },
        showMessage = { key ->
            if (key == POST_GONE_KEY) updateState { it.copy(gone = true, deleted = false) }
            else updateState { it.copy(message = key) }
        }
    )

    private val comments = PostComments(
        scope = screenModelScope,
        groupUseCase = groupUseCase,
        postId = postId,
        state = { currentState },
        update = { reducer -> updateState(reducer) },
        changePost = { transform -> changePost(transform) },
        postGone = { gone() }
    )

    override val state = stateOnStart {
        if (currentState.post == null && currentState.error.isEmpty() && !currentState.gone) loadPost()
        comments.loadIfNeeded()
    }

    init {
        screenModelScope.launch {
            GroupUpdates.changes.collect { change ->
                when (change) {
                    // Saved in the editor: its text and media.
                    is GroupUpdates.Change.PostSaved -> if (change.post.id == postId) {
                        val saved = change.post
                        updateState { s ->
                            s.copy(post = s.post?.copy(body = saved.body, media = saved.media, edited = saved.edited, updatedAt = saved.updatedAt))
                        }
                    }
                    is GroupUpdates.Change.PostGone ->
                        if (change.postId == postId) updateState { if (it.deleted) it else it.copy(gone = true) }
                    // Created / Edited are about groups; PostChanged is this page's own news.
                    is GroupUpdates.Change.Created, is GroupUpdates.Change.Edited, is GroupUpdates.Change.PostChanged -> Unit
                }
            }
        }
    }

    override fun onEvent(event: PostEvent) {
        when (event) {
            PostEvent.Retry -> {
                loadPost()
                comments.loadIfNeeded()
            }
            PostEvent.Refresh -> {
                loadPost()
                comments.refresh()
            }
            PostEvent.ClearMessage -> updateState { it.copy(message = "") }
            PostEvent.LoadMoreComments -> comments.loadMore()
            PostEvent.RefreshComments -> comments.refresh()
            is PostEvent.InputChanged -> updateState { it.copy(input = event.text.take(POST_COMMENT_MAX_LENGTH)) }
            PostEvent.Send -> comments.send()
            is PostEvent.ReplyTo -> updateState { it.copy(replyingTo = event.comment) }
            PostEvent.CancelReply -> updateState { it.copy(replyingTo = null) }
            is PostEvent.ToggleReplies -> comments.toggleReplies(event.commentId)
            is PostEvent.LoadMoreReplies -> comments.loadMoreReplies(event.commentId)
            is PostEvent.ToggleLike -> comments.toggleLike(event.commentId)
            is PostEvent.DeleteComment -> comments.delete(event.commentId)
            PostEvent.ToggleReaction -> postActions.toggleLike(postId)
            is PostEvent.React -> postActions.react(postId, event.reaction)
            PostEvent.DeletePost -> postActions.delete(postId)
        }
    }

    /** With the post on screen a failure is a message; with none it is the error (or gone) view. */
    private fun loadPost() {
        if (loading) return
        loading = true
        screenModelScope.launch {
            try {
                groupUseCase.getPost(postId) { response ->
                    when (response) {
                        is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                        is RequestState.Success -> {
                            val post = response.data.data
                            if (post == null) {
                                updateState { it.copy(isLoading = false, error = if (it.post == null) GENERIC_ERROR_KEY else "") }
                            } else {
                                val before = currentState.post
                                updateState { it.copy(post = post, isLoading = false, error = "", gone = false) }
                                // The feed shows the counts this page shows.
                                if (post != before) GroupUpdates.postChanged(post)
                            }
                        }
                        is RequestState.Error -> if (response.code == StatusCode.NotFound) {
                            updateState { it.copy(isLoading = false, error = "") }
                            gone()
                        } else {
                            val failure = response.message.screenErrorKey()
                            updateState {
                                if (it.post != null) it.copy(isLoading = false, message = failure)
                                else it.copy(isLoading = false, error = failure)
                            }
                        }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    /** The post was deleted elsewhere: the gone view here, and its row leaves the feed. */
    private fun gone() {
        updateState { it.copy(gone = true) }
        GroupUpdates.postGone(postId)
    }

    /** Changes the post on screen and tells the feed. */
    private fun changePost(transform: (Post) -> Post) {
        val before = currentState.post ?: return
        val after = transform(before)
        if (after == before) return
        updateState { it.copy(post = after) }
        GroupUpdates.postChanged(after)
    }
}
