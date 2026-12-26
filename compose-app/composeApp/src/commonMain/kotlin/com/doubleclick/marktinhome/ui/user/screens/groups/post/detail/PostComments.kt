package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.CommentLike
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.domain.model.group.PostCommentRequest
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.domain.usecase.PostCommentsPager
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The comments part of the post page, kept apart from [PostViewModel] (which owns the post): the
 * comments one page at a time (see [PostCommentsPager]), each comment's replies, sending, likes and
 * deletes. It reads and changes the page's state through [state] / [update], and the post's
 * `commentCount` through [changePost].
 *
 * - A new comment goes at the end of the list when its last page is loaded; otherwise it only counts
 *   (it comes with the next page). A reply goes under its top-level comment, whose replies open.
 * - A like shows at once; the server's counts then replace it, and a failure puts it back.
 * - A 404 on an action against a comment, or the 422 on `parentCommentId` for a reply, means the
 *   comment was deleted meanwhile: it leaves the list with its replies, with [COMMENT_GONE_KEY].
 */
internal class PostComments(
    private val scope: CoroutineScope,
    private val groupUseCase: GroupUseCase,
    private val postId: Long,
    private val state: () -> PostState,
    private val update: ((PostState) -> PostState) -> Unit,
    private val changePost: ((Post) -> Post) -> Unit,
    private val postGone: () -> Unit
) {
    private val pager = PostCommentsPager(groupUseCase)
    // The comments' previous page state was loading: a failure is shown once, when that load ends.
    private var commentsWereLoading = false
    // Set before launch, so a second tap right behind the first sends nothing.
    private var sending = false
    private val loadingReplies = mutableSetOf<Long>()
    private val liking = mutableSetOf<Long>()
    private val deleting = mutableSetOf<Long>()

    init {
        scope.launch {
            pager.state.collect { paged -> onPage(paged) }
        }
    }

    /** The first page, once. */
    fun loadIfNeeded() {
        if (pager.state.value.query == null) scope.launch { pager.load(postId) }
    }

    fun loadMore() {
        scope.launch { pager.loadMore() }
    }

    /** The first page again, and the replies on screen (hidden ones load again when opened). */
    fun refresh() {
        scope.launch { pager.refresh() }
        val shown = state().replies.filterValues { it.expanded }
        update { it.copy(replies = shown) }
        shown.keys.forEach { loadReplies(it, page = 1, replace = true) }
    }

    fun toggleReplies(commentId: Long) {
        val current = state().replies[commentId]
        if (current == null || (!current.loaded && !current.isLoading)) {
            setReplies(commentId) { it.copy(expanded = true) }
            loadReplies(commentId, page = 1)
        } else {
            setReplies(commentId) { it.copy(expanded = !it.expanded) }
        }
    }

    /** The next page of replies, or the failed one again. */
    fun loadMoreReplies(commentId: Long) {
        val current = state().replies[commentId] ?: return
        when {
            !current.loaded -> loadReplies(commentId, page = 1)
            current.hasMore || current.error.isNotEmpty() -> loadReplies(commentId, page = current.page + 1)
        }
    }

    fun send() {
        val now = state()
        val text = now.input.trim()
        if (text.isEmpty() || sending) return
        sending = true
        // A reply to a reply goes under the same comment (replies are one level deep).
        val parentId = now.replyingTo?.let { it.parentCommentId ?: it.id }
        update { it.copy(isSending = true) }
        scope.launch {
            // Leaving the screen does not cancel a comment the user sent.
            withContext(NonCancellable) {
                try {
                    groupUseCase.addComment(postId, PostCommentRequest(text, parentId)) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                update { it.copy(isSending = false, input = "", replyingTo = null) }
                                response.data.data?.let { added(it, parentId) }
                            }
                            is RequestState.Error -> {
                                update { it.copy(isSending = false) }
                                sendFailed(response, parentId)
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    sending = false
                }
            }
        }
    }

    fun toggleLike(commentId: Long) {
        val comment = find(commentId) ?: return
        if (!liking.add(commentId)) return
        val wanted = !comment.likedByMe
        changeComment(commentId) {
            it.copy(likedByMe = wanted, likeCount = (it.likeCount + if (wanted) 1 else -1).coerceAtLeast(0))
        }
        scope.launch {
            try {
                val answer: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit = { response ->
                    when (response) {
                        is RequestState.Success -> response.data.data?.let { like ->
                            changeComment(commentId) { it.copy(likeCount = like.likeCount, likedByMe = like.likedByMe) }
                        }
                        is RequestState.Error ->
                            if (response.code == StatusCode.NotFound) {
                                remove(commentId, gone = true)
                            } else {
                                changeComment(commentId) { it.copy(likeCount = comment.likeCount, likedByMe = comment.likedByMe) }
                                update { it.copy(message = response.message.screenErrorKey()) }
                            }
                        else -> Unit
                    }
                }
                if (wanted) groupUseCase.likeComment(commentId, answer) else groupUseCase.unlikeComment(commentId, answer)
            } finally {
                liking.remove(commentId)
            }
        }
    }

    /** A comment or a reply (after the screen's confirmation); a second call while it runs is ignored. */
    fun delete(commentId: Long) {
        if (find(commentId) == null || !deleting.add(commentId)) return
        scope.launch {
            // Leaving the screen does not cancel a delete the user confirmed.
            withContext(NonCancellable) {
                try {
                    groupUseCase.deleteComment(commentId) { response ->
                        when (response) {
                            is RequestState.Success -> remove(commentId, gone = false)
                            is RequestState.Error ->
                                if (response.code == StatusCode.NotFound) remove(commentId, gone = true)
                                // A 403 (rights changed meanwhile) shows the server's text.
                                else update { it.copy(message = response.message.screenErrorKey()) }
                            else -> Unit
                        }
                    }
                } finally {
                    deleting.remove(commentId)
                }
            }
        }
    }

    private fun sendFailed(response: RequestState.Error, parentId: Long?) {
        val parentGone = response.code == StatusCode.NotFound ||
            (response.code == StatusCode.UnProcessableEntity && PARENT_FIELD in response.fieldErrors)
        when {
            // The text stays, to send as a comment.
            parentId != null && parentGone -> {
                update { it.copy(replyingTo = null) }
                remove(parentId, gone = true)
            }
            parentId == null && response.code == StatusCode.NotFound -> postGone()
            // The text stays so the user can send it again.
            else -> update { it.copy(message = response.toErrorDisplay(emptySet()).message.screenErrorKey()) }
        }
    }

    private fun added(comment: PostComment, parentId: Long?) {
        if (parentId == null) {
            val paged = pager.state.value
            if (paged.page >= 1 && !paged.hasMore) pager.mutate { rows -> (rows + comment).distinctBy { it.id } }
        } else {
            val parent = find(parentId)
            val before = state().replies[parentId]
            changeComment(parentId) { it.copy(replyCount = it.replyCount + 1) }
            setReplies(parentId) { it.copy(items = it.items.withReplies(listOf(comment)), expanded = true) }
            when {
                before?.loaded == true || before?.isLoading == true -> Unit
                // The others are on the server: they load around it.
                (parent?.replyCount ?: 0) > 0 -> loadReplies(parentId, page = 1)
                else -> setReplies(parentId) { it.copy(page = 1, lastPage = 1) }
            }
        }
        changePost { it.copy(commentCount = it.commentCount + 1) }
    }

    /** [replace]: a refresh, the page replaces the replies shown; otherwise it adds to them. */
    private fun loadReplies(commentId: Long, page: Int, replace: Boolean = false) {
        if (!loadingReplies.add(commentId)) return
        setReplies(commentId) { it.copy(isLoading = true, error = "") }
        scope.launch {
            try {
                groupUseCase.getReplies(commentId, page) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val body = response.data
                            updateReplies(commentId) {
                                it.copy(
                                    items = (if (replace) emptyList() else it.items).withReplies(body.data),
                                    page = page,
                                    lastPage = body.meta.lastPage,
                                    isLoading = false,
                                    error = ""
                                )
                            }
                        }
                        is RequestState.Error ->
                            if (response.code == StatusCode.NotFound) remove(commentId, gone = true)
                            else updateReplies(commentId) { it.copy(isLoading = false, error = response.message.screenErrorKey()) }
                        else -> Unit
                    }
                }
            } finally {
                loadingReplies.remove(commentId)
            }
        }
    }

    /** Takes the comment (and its replies) or the reply away; the counts follow. */
    private fun remove(commentId: Long, gone: Boolean) {
        val comment = find(commentId)
        if (comment != null) {
            val parentId = comment.parentCommentId
            if (parentId == null) {
                pager.mutate { rows -> rows.filterNot { it.id == commentId } }
                update { s ->
                    val answered = s.replyingTo?.let { it.id == commentId || it.parentCommentId == commentId } == true
                    s.copy(replies = s.replies - commentId, replyingTo = if (answered) null else s.replyingTo)
                }
                changePost { it.copy(commentCount = (it.commentCount - 1 - comment.replyCount).coerceAtLeast(0)) }
            } else {
                updateReplies(parentId) { r -> r.copy(items = r.items.filterNot { it.id == commentId }) }
                update { s -> if (s.replyingTo?.id == commentId) s.copy(replyingTo = null) else s }
                changeComment(parentId) { it.copy(replyCount = (it.replyCount - 1).coerceAtLeast(0)) }
                changePost { it.copy(commentCount = (it.commentCount - 1).coerceAtLeast(0)) }
            }
        }
        if (gone) update { it.copy(message = COMMENT_GONE_KEY) }
    }

    /** A top-level comment or a reply on screen. */
    private fun find(commentId: Long): PostComment? =
        pager.state.value.items.firstOrNull { it.id == commentId }
            ?: state().replies.values.firstNotNullOfOrNull { r -> r.items.firstOrNull { it.id == commentId } }

    private fun changeComment(commentId: Long, transform: (PostComment) -> PostComment) {
        if (pager.state.value.items.any { it.id == commentId }) {
            pager.mutate { rows -> rows.map { if (it.id == commentId) transform(it) else it } }
        } else {
            update { s ->
                s.copy(replies = s.replies.mapValues { (_, r) ->
                    if (r.items.none { it.id == commentId }) r
                    else r.copy(items = r.items.map { if (it.id == commentId) transform(it) else it })
                })
            }
        }
    }

    /** Changes a comment's replies, starting them when it has none yet. */
    private fun setReplies(commentId: Long, transform: (RepliesUi) -> RepliesUi) =
        update { s -> s.copy(replies = s.replies + (commentId to transform(s.replies[commentId] ?: RepliesUi()))) }

    /** Changes a comment's replies only while they are there (the comment may have been removed meanwhile). */
    private fun updateReplies(commentId: Long, transform: (RepliesUi) -> RepliesUi) =
        update { s -> s.replies[commentId]?.let { s.copy(replies = s.replies + (commentId to transform(it))) } ?: s }

    private fun onPage(paged: Pager.State<Long, PostComment>) {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        // With comments on screen a failed refresh is a message; with none it is the error row. Only
        // when that load ends: a later change to the rows (a like) must not show it again.
        val refreshFailed = commentsWereLoading && !paged.isLoading && failure.isNotEmpty() && paged.items.isNotEmpty()
        commentsWereLoading = paged.isLoading
        update {
            it.copy(
                comments = paged.items,
                page = paged.page,
                lastPage = paged.lastPage,
                total = paged.total,
                isLoadingComments = paged.isLoading,
                isLoadingMoreComments = paged.isLoadingMore,
                commentsError = if (paged.items.isEmpty()) failure else "",
                loadMoreError = paged.loadMoreError.takeIf { e -> e.isNotEmpty() }?.screenErrorKey().orEmpty(),
                message = if (refreshFailed) failure else it.message
            )
        }
    }

    private companion object {
        const val PARENT_FIELD = "parentCommentId"
    }
}

/** Replies oldest first (ids grow with time), each once: a reply I sent stays in place when its page arrives. */
private fun List<PostComment>.withReplies(more: List<PostComment>): List<PostComment> =
    (this + more).distinctBy { it.id }.sortedBy { it.id }
