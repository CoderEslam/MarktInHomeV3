package com.doubleclick.marktinhome.ui.user.screens.admin

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow

/** The admin form saved something: the open lists reload. */
object AdminCatalogUpdates {
    // A listener that falls behind loses the oldest change, never the newest: tryEmit always succeeds.
    private val _events = MutableSharedFlow<Unit>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<Unit> = _events.asSharedFlow()

    /** How many screens listen now (tests check that none is left behind). */
    val subscriptionCount: StateFlow<Int> get() = _events.subscriptionCount

    fun changed() {
        _events.tryEmit(Unit)
    }
}
