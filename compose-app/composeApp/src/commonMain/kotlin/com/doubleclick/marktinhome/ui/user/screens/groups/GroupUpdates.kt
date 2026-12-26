package com.doubleclick.marktinhome.ui.user.screens.groups

import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Tells the open group screens what changed elsewhere: a group was created (the list reloads) or
 * edited on the Edit group screen (its page shows the saved group, the list reloads), or a post was
 * saved in the post editor (its group's page puts a new one first and an edited one in its row), or
 * turned out to be deleted while being edited or on its own page (its group's page takes it away), or
 * its reactions or comments changed on its own page (its row in the feed follows, if shown).
 */
internal object GroupUpdates {
    sealed interface Change {
        data class Created(val group: Group) : Change
        data class Edited(val group: Group) : Change
        /** [isNew]: created, not edited (the groups list shows post counts). */
        data class PostSaved(val post: Post, val isNew: Boolean) : Change
        data class PostGone(val postId: Long) : Change
        /** The post page changed its reactions or comment count: replaces its row if shown, never adds one. */
        data class PostChanged(val post: Post) : Change
    }

    // A listener that falls behind loses the oldest change, never the newest: tryEmit always succeeds.
    private val _changes = MutableSharedFlow<Change>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val changes: SharedFlow<Change> = _changes.asSharedFlow()

    /** How many screens listen now (tests check that none is left behind). */
    internal val subscriptionCount: StateFlow<Int> get() = _changes.subscriptionCount

    fun created(group: Group) {
        _changes.tryEmit(Change.Created(group))
    }

    fun edited(group: Group) {
        _changes.tryEmit(Change.Edited(group))
    }

    fun postSaved(post: Post, isNew: Boolean) {
        _changes.tryEmit(Change.PostSaved(post, isNew))
    }

    fun postGone(postId: Long) {
        _changes.tryEmit(Change.PostGone(postId))
    }

    fun postChanged(post: Post) {
        _changes.tryEmit(Change.PostChanged(post))
    }
}
