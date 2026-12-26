package com.doubleclick.marktinhome.ui.user.screens.groups.group

import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post

data class GroupState(
    val group: Group? = null,
    val isLoading: Boolean = true,
    /** The first load failed and there is nothing to show: the error view with Retry. */
    val error: String = "",
    /** One-shot snackbar text (resource key or ServerMessage text), cleared with `ClearMessage`. */
    val message: String = "",
    /** The group does not exist (404): "no longer available" with Back. */
    val gone: Boolean = false,
    /** The feed under the header, newest first (see `PostsPager`). */
    val posts: List<Post> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoadingPosts: Boolean = true,
    val isLoadingMorePosts: Boolean = false,
    /** The first page of posts failed and there are none to show: an error row with Retry. */
    val postsError: String = "",
    /** The next page failed: the posts stay, the footer offers a retry. */
    val loadMoreError: String = "",
    /** A first answer came for the posts: later loads show the spinner, not the skeleton. */
    val postsLoaded: Boolean = false,
    /** My new post was put first: the feed scrolls to the top once, then sends `ScrolledToTop`. */
    val scrollToTop: Boolean = false
) {
    /** Only the owner may edit the group. */
    val canEdit: Boolean get() = group?.isOwner == true

    /** The group or its posts are on screen while they load again (pull to refresh). */
    val isRefreshing: Boolean get() = (isLoading && group != null) || (isLoadingPosts && posts.isNotEmpty())

    val hasMorePosts: Boolean get() = page in 1 until lastPage

    /** The very first page of posts is loading. */
    val showPostsSkeleton: Boolean get() = isLoadingPosts && posts.isEmpty() && !postsLoaded
}
