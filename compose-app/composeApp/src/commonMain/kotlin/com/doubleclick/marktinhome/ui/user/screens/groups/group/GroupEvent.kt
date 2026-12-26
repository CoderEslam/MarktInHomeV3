package com.doubleclick.marktinhome.ui.user.screens.groups.group

import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.Reaction

sealed interface GroupEvent {
    data object Retry : GroupEvent
    /** Pull to refresh: the group and its first page of posts. */
    data object Refresh : GroupEvent
    /** The group was saved on the Edit group screen. */
    data class GroupEdited(val group: Group) : GroupEvent
    data object ClearMessage : GroupEvent
    data object LoadMorePosts : GroupEvent
    /** The posts' first page again (Retry after it failed). */
    data object RefreshPosts : GroupEvent
    /** A long press on the reaction button, then a reaction picked. */
    data class React(val postId: Long, val reaction: Reaction) : GroupEvent
    /** A tap on the reaction button: LIKE, or my reaction taken back. */
    data class ToggleLike(val postId: Long) : GroupEvent
    /** Confirmed in the dialog. */
    data class DeletePost(val postId: Long) : GroupEvent
    /** A post saved in the post editor: a new one ([isNew]) goes first, an edited one replaces its row if shown. */
    data class PostSaved(val post: Post, val isNew: Boolean) : GroupEvent
    /** The feed was scrolled to the top after [GroupState.scrollToTop]. */
    data object ScrolledToTop : GroupEvent
}
