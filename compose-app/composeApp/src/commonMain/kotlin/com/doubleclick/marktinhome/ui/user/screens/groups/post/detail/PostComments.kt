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
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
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
 *   (it comes with the next page). One sent while a page loads is put back at the end if that page is
 *   the last and came without it. A reply goes under its top-level comment, whose replies open.
 * - A like shows at once; the server's counts then replace it, and a failure undoes only my change.
 *   One request at a time per comment: a tap while one is in flight is sent once it is answered.
 * - A refresh makes the reply pages still in flight stale: their answers are dropped.
 * - Leaving the screen cancels no write the user started (a comment, a like, a delete).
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
    // Per top-level comment: bumped by a refresh, so a reply page asked for before it is dropped.
    private val repliesGeneration = mutableMapOf<Long, Int>()
    // Per comment with a like request running: the choice wanted now and what the server last confirmed.
    private val wantedLikes = mutableMapOf<Long, Boolean>()
    private val confirmedLikes = mutableMapOf<Long, Boolean>()
    private val deleting = mutableSetOf<Long>()
    // My top-level comments added while a page of comments was loading: that page may come without them.
    private val sentDuringLoad = mutableListOf<PostComment>()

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
        // Every reply page asked for until now is stale (the dropped ones would land in a fresh entry).
        state().replies.keys.forEach { id ->
            repliesGeneration[id] = (repliesGeneration[id] ?: 0) + 1
            loadingReplies -= id
        }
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
        val answered = now.replyingTo
        val parentId = answered?.let { it.parentCommentId ?: it.id }
        update { it.copy(isSending = true) }
        scope.launch {
            // Leaving the screen does not cancel a comment the user sent.
            withContext(NonCancellable) {
                try {
                    groupUseCase.addComment(postId, PostCommentRequest(text, parentId)) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                // Only what was sent is cleared: text typed or a reply chosen meanwhile stays.
                                update {
                                    it.copy(
                                        isSending = false,
                                        input = if (it.input.trim() == text) "" else it.input,
                                        replyingTo = if (it.replyingTo == answered) null else it.replyingTo
                                    )
                                }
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
        val running = wantedLikes.containsKey(commentId)
        if (!running) confirmedLikes[commentId] = comment.likedByMe
        val wanted = !comment.likedByMe
        wantedLikes[commentId] = wanted
        changeComment(commentId) { it.withLike(wanted) }
        // The request in flight sends this choice once it is answered.
        if (running) return
        scope.launch {
            // Leaving the screen does not cancel a like the user chose, nor the newer choice queued.
            withContext(NonCancellable) {
                try {
                    sendLikes(commentId)
                } finally {
                    wantedLikes.remove(commentId)
                    confirmedLikes.remove(commentId)
                }
            }
        }
    }

    /** Sends the wanted like until the server has the last choice (or a request fails). */
    private suspend fun sendLikes(commentId: Long) {
        while (true) {
            val sent = wantedLikes[commentId] ?: return
            var like: CommentLike? = null
            var failure: RequestState.Error? = null
            val answer: (RequestState<ApiBaseResponse<CommentLike>>) -> Unit = { response ->
                when (response) {
                    is RequestState.Success -> like = response.data.data
                    is RequestState.Error -> failure = response
                    else -> Unit
                }
            }
            if (sent) groupUseCase.likeComment(commentId, answer) else groupUseCase.unlikeComment(commentId, answer)

            val error = failure
            val result = like
            if (error?.code == StatusCode.NotFound) {
                remove(commentId, gone = true)
                return
            }
            if (result != null) confirmedLikes[commentId] = result.likedByMe
            when {
                // A newer choice came while this one was in flight: send it now.
                wantedLikes[commentId] != sent -> continue
                result != null -> changeComment(commentId) { it.copy(likeCount = result.likeCount, likedByMe = result.likedByMe) }
                else -> {
                    // Undo only my change, on the row as it is now (a refresh may have brought newer counts).
                    confirmedLikes[commentId]?.let { back -> changeComment(commentId) { it.withLike(back) } }
                    update { it.copy(message = error?.message?.screenErrorKey() ?: GENERIC_ERROR_KEY) }
                }
            }
            return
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
            // Counted only: it comes with a later page.
            else pager.addToTotal(1)
            if (paged.isLoading || paged.isLoadingMore) sentDuringLoad += comment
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
        val generation = repliesGeneration[commentId] ?: 0
        val stale = { (repliesGeneration[commentId] ?: 0) != generation }
        setReplies(commentId) { it.copy(isLoading = true, error = "") }
        scope.launch {
            try {
                groupUseCase.getReplies(commentId, page) { response ->
                    // Asked for before a refresh: dropped.
                    if (stale()) return@getReplies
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
                if (!stale()) loadingReplies.remove(commentId)
            }
        }
    }

    /** Takes the comment (and its replies) or the reply away; the counts follow. */
    private fun remove(commentId: Long, gone: Boolean) {
        val comment = find(commentId)
        if (comment != null) {
            val parentId = comment.parentCommentId
            if (parentId == null) {
                sentDuringLoad.removeAll { it.id == commentId }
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
        if (sentDuringLoad.isNotEmpty() && !paged.isLoading && !paged.isLoadingMore) {
            val missing = sentDuringLoad.filter { mine -> paged.items.none { it.id == mine.id } }
            sentDuringLoad.clear()
            // The last page came without them (read before they were added): they go back at the end.
            if (missing.isNotEmpty() && paged.page >= 1 && !paged.hasMore) pager.mutate { rows -> (rows + missing).distinctBy { it.id } }
        }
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

/** The comment with my like set to [liked], the count following (one per person). */
private fun PostComment.withLike(liked: Boolean): PostComment =
    if (likedByMe == liked) this
    else copy(likedByMe = liked, likeCount = (likeCount + if (liked) 1 else -1).coerceAtLeast(0))

/** Replies oldest first (ids grow with time), each once: a reply I sent stays in place when its page arrives. */
private fun List<PostComment>.withReplies(more: List<PostComment>): List<PostComment> =
    (this + more).distinctBy { it.id }.sortedBy { it.id }
