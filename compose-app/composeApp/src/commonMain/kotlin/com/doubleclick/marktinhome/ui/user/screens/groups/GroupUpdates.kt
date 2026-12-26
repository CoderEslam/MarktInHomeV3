package com.doubleclick.marktinhome.ui.user.screens.groups

import com.doubleclick.domain.model.group.Group
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Tells the open group screens what changed elsewhere: a group was created (the list reloads) or
 * edited on the Edit group screen (its page shows the saved group, the list reloads).
 */
internal object GroupUpdates {
    sealed interface Change {
        data class Created(val group: Group) : Change
        data class Edited(val group: Group) : Change
    }

    private val _changes = MutableSharedFlow<Change>(extraBufferCapacity = 8)
    val changes: SharedFlow<Change> = _changes.asSharedFlow()

    fun created(group: Group) {
        _changes.tryEmit(Change.Created(group))
    }

    fun edited(group: Group) {
        _changes.tryEmit(Change.Edited(group))
    }
}
