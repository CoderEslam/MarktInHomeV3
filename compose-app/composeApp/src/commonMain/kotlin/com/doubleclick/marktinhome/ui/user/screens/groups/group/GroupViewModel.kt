package com.doubleclick.marktinhome.ui.user.screens.groups.group

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.domain.usecase.PostsPager
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.PostActions
import kotlinx.coroutines.launch

/**
 * One group's page for [groupId] (a numeric id or an old Firebase key, as the backend accepts both):
 * the group, then its posts one page at a time (see [PostsPager]) once the group's numeric id is known.
 * Reactions and deletes go through [PostActions]; posts saved in the editor come through [GroupUpdates].
 */
class GroupViewModel(
    private val groupUseCase: GroupUseCase,
    private val groupId: String
) : BaseViewModel<GroupState, GroupEvent>(GroupState()) {

    private var loading = false
    // The posts' previous page state was loading: a failure is shown once, when that load ends.
    private var postsWereLoading = false
    private val pager = PostsPager(groupUseCase)
    private val postActions = PostActions(
        scope = screenModelScope,
        groupUseCase = groupUseCase,
        find = { id -> pager.state.value.items.firstOrNull { it.id == id } },
        change = { id, transform -> pager.mutate { rows -> rows.map { if (it.id == id) transform(it) else it } } },
        remove = { id ->
            pager.mutate { rows -> rows.filterNot { it.id == id } }
            // The groups list shows post counts: it reloads.
            GroupUpdates.postGone(id)
        },
        showMessage = { key -> updateState { it.copy(message = key) } }
    )

    override val state = stateOnStart {
        if (currentState.group == null && currentState.error.isEmpty() && !currentState.gone) load()
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> onPage(paged) }
        }
        screenModelScope.launch {
            GroupUpdates.changes.collect { change ->
                when (change) {
                    is GroupUpdates.Change.Edited ->
                        if (change.group.id == currentState.group?.id) onEvent(GroupEvent.GroupEdited(change.group))
                    is GroupUpdates.Change.PostSaved -> onEvent(GroupEvent.PostSaved(change.post, change.isNew))
                    // Deleted meanwhile (the editor's save got a 404): its row goes too.
                    is GroupUpdates.Change.PostGone -> pager.mutate { rows -> rows.filterNot { it.id == change.postId } }
                    // Reacted to or commented on its own page: the row follows (a post not shown stays out).
                    is GroupUpdates.Change.PostChanged -> pager.mutate { rows ->
                        rows.map { if (it.id == change.post.id) change.post else it }
                    }
                    is GroupUpdates.Change.Created -> Unit
                }
            }
        }
    }

    override fun onEvent(event: GroupEvent) {
        when (event) {
            GroupEvent.Retry -> load()
            GroupEvent.Refresh -> {
                load()
                screenModelScope.launch { pager.refresh() }
            }
            is GroupEvent.GroupEdited -> updateState { it.copy(group = event.group) }
            GroupEvent.ClearMessage -> updateState { it.copy(message = "") }
            GroupEvent.LoadMorePosts -> screenModelScope.launch { pager.loadMore() }
            GroupEvent.RefreshPosts -> screenModelScope.launch { pager.refresh() }
            is GroupEvent.React -> postActions.react(event.postId, event.reaction)
            is GroupEvent.ToggleLike -> postActions.toggleLike(event.postId)
            is GroupEvent.DeletePost -> postActions.delete(event.postId)
            is GroupEvent.PostSaved -> onPostSaved(event.post, event.isNew)
            GroupEvent.ScrolledToTop -> updateState { it.copy(scrollToTop = false) }
        }
    }

    /** Runs the screen's [scroll] to the new post, then takes the flag, also when the touch cancels the scroll. */
    suspend fun showNewPost(scroll: suspend () -> Unit) {
        try {
            scroll()
        } finally {
            onEvent(GroupEvent.ScrolledToTop)
        }
    }

    /** With the group on screen a failure is a message; with none it is the error (or gone) view. */
    private fun load() {
        if (loading) return
        loading = true
        screenModelScope.launch {
            var loaded: Group? = null
            try {
                groupUseCase.getGroup(groupId) { response ->
                    when (response) {
                        is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                        is RequestState.Success -> updateState {
                            val group = response.data.data
                            if (group == null) {
                                it.copy(isLoading = false, error = if (it.group == null) GENERIC_ERROR_KEY else "")
                            } else {
                                loaded = group
                                it.copy(group = group, isLoading = false, error = "", gone = false)
                            }
                        }
                        is RequestState.Error -> updateState {
                            val failure = response.message.screenErrorKey()
                            when {
                                response.code == StatusCode.NotFound -> it.copy(isLoading = false, gone = true, error = "")
                                it.group != null -> it.copy(isLoading = false, message = failure)
                                else -> it.copy(isLoading = false, error = failure)
                            }
                        }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
            // The feed takes the numeric id, known only now: its first page once per group.
            val group = loaded
            if (group != null && pager.state.value.query != group.id) pager.load(group.id)
        }
    }

    /**
     * A new post goes first (once) and the feed scrolls to it; an edited one replaces its row if shown
     * and is never added. Posts of other groups are not this page's.
     */
    private fun onPostSaved(post: Post, isNew: Boolean) {
        val shownId = currentState.group?.id ?: return
        if (post.groupId != shownId || pager.state.value.query != shownId) return
        val shown = pager.state.value.items.any { it.id == post.id }
        pager.mutate { rows ->
            if (shown) rows.map { if (it.id == post.id) post else it }
            else if (isNew) listOf(post) + rows
            else rows
        }
        if (isNew && !shown) updateState { it.copy(scrollToTop = true) }
    }

    private fun onPage(paged: Pager.State<Long, Post>) {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        // With posts on screen a failed refresh is a message; with none it is the error row. Only
        // when that load ends: a later change to the rows (a reaction) must not show it again.
        val refreshFailed = postsWereLoading && !paged.isLoading && failure.isNotEmpty() && paged.items.isNotEmpty()
        postsWereLoading = paged.isLoading
        updateState {
            it.copy(
                posts = paged.items,
                page = paged.page,
                lastPage = paged.lastPage,
                total = paged.total,
                isLoadingPosts = paged.isLoading,
                isLoadingMorePosts = paged.isLoadingMore,
                postsError = if (paged.items.isEmpty()) failure else "",
                loadMoreError = paged.loadMoreError.takeIf { e -> e.isNotEmpty() }?.screenErrorKey().orEmpty(),
                message = if (refreshFailed) failure else it.message,
                // The pager starts "loading" before it has a query: only a real answer counts.
                postsLoaded = it.postsLoaded || (paged.query != null && !paged.isLoading)
            )
        }
    }
}
