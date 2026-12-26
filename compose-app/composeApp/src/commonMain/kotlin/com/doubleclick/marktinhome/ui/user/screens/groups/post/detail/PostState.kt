package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostComment

/** The backend's limit on a comment's text. */
const val POST_COMMENT_MAX_LENGTH = 2000

/** "This comment is no longer available.": the comment was deleted meanwhile (a 404 or 422 on an action). */
const val COMMENT_GONE_KEY = "comment_gone"

/** One comment's replies, loaded on its first "View N replies" (oldest first) and kept when hidden. */
data class RepliesUi(
    val items: List<PostComment> = emptyList(),
    /** Last page loaded (0 before the first one arrives). */
    val page: Int = 0,
    val lastPage: Int = 1,
    val isLoading: Boolean = false,
    /** A page failed: the replies stay, a row offers a retry. */
    val error: String = "",
    /** Shown under the comment ("Hide replies" collapses them without losing them). */
    val expanded: Boolean = false
) {
    val loaded: Boolean get() = page >= 1
    val hasMore: Boolean get() = page in 1 until lastPage
}

data class PostState(
    val post: Post? = null,
    val isLoading: Boolean = true,
    /** The post failed to load and there is nothing to show: the error view with Retry. */
    val error: String = "",
    /** One-shot snackbar text (resource key or ServerMessage text), cleared with `ClearMessage`. */
    val message: String = "",
    /** The post does not exist (404): "no longer available" with Back. */
    val gone: Boolean = false,
    /** I deleted the post: the page closes. */
    val deleted: Boolean = false,
    /** The top-level comments, oldest first (see `PostCommentsPager`). */
    val comments: List<PostComment> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    val isLoadingComments: Boolean = true,
    val isLoadingMoreComments: Boolean = false,
    /** The first page of comments failed and there are none to show: an error row with Retry. */
    val commentsError: String = "",
    /** The next page failed: the comments stay, the footer offers a retry. */
    val loadMoreError: String = "",
    /** Per top-level comment id. */
    val replies: Map<Long, RepliesUi> = emptyMap(),
    val input: String = "",
    /** The comment (or reply) the input answers; the reply goes under its top-level comment. */
    val replyingTo: PostComment? = null,
    val isSending: Boolean = false
) {
    val hasMoreComments: Boolean get() = page in 1 until lastPage

    /** The post or its comments are on screen while they load again (pull to refresh). */
    val isRefreshing: Boolean get() = (isLoading && post != null) || (isLoadingComments && comments.isNotEmpty())

    val canSend: Boolean get() = input.isNotBlank() && !isSending
}
