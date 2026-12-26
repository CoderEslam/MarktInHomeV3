package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.domain.model.group.Reaction

sealed interface PostEvent {
    /** The post again after it failed to load. */
    data object Retry : PostEvent
    /** Pull to refresh: the post, its first page of comments and the replies on screen. */
    data object Refresh : PostEvent
    data object ClearMessage : PostEvent
    data object LoadMoreComments : PostEvent
    /** The comments' first page again (Retry after it failed). */
    data object RefreshComments : PostEvent
    data class InputChanged(val text: String) : PostEvent
    data object Send : PostEvent
    /** Reply on a comment, or on a reply (the answer then goes under its comment). */
    data class ReplyTo(val comment: PostComment) : PostEvent
    data object CancelReply : PostEvent
    /** "View N replies" / "Hide replies". */
    data class ToggleReplies(val commentId: Long) : PostEvent
    data class LoadMoreReplies(val commentId: Long) : PostEvent
    /** Like on a comment or a reply. */
    data class ToggleLike(val commentId: Long) : PostEvent
    /** A comment or a reply, confirmed in the dialog. */
    data class DeleteComment(val commentId: Long) : PostEvent
    /** A tap on the post's reaction button: LIKE, or my reaction taken back. */
    data object ToggleReaction : PostEvent
    /** A long press on the post's reaction button, then a reaction picked. */
    data class React(val reaction: Reaction) : PostEvent
    /** The post, confirmed in the dialog. */
    data object DeletePost : PostEvent
}
