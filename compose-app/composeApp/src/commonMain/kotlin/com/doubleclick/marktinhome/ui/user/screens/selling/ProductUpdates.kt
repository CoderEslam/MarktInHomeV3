package com.doubleclick.marktinhome.ui.user.screens.selling

import com.doubleclick.domain.model.catalog.ProductDetail
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow

/** "This product is no longer for sale.": the product was deleted (here, elsewhere, or a 404 on save). */
const val PRODUCT_GONE_KEY = "product_gone"

/** What happened to one of my products in the editor or on its own page. */
sealed interface ProductChange {
    /** [isNew]: created, not edited (My products puts a new one first and replaces an edited one in place). */
    data class Saved(val product: ProductDetail, val isNew: Boolean) : ProductChange
    data class Deleted(val id: Long) : ProductChange
}

/**
 * Tells the open screens what changed elsewhere: My products takes a deleted row away or shows a
 * saved one, and an open product page shows the edit or "This product is no longer for sale.".
 */
object ProductUpdates {
    // A listener that falls behind loses the oldest change, never the newest: tryEmit always succeeds.
    private val _events = MutableSharedFlow<ProductChange>(extraBufferCapacity = 16, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<ProductChange> = _events.asSharedFlow()

    /** How many screens listen now (tests check that none is left behind). */
    val subscriptionCount: StateFlow<Int> get() = _events.subscriptionCount

    fun saved(product: ProductDetail, isNew: Boolean) {
        _events.tryEmit(ProductChange.Saved(product, isNew))
    }

    fun deleted(id: Long) {
        _events.tryEmit(ProductChange.Deleted(id))
    }
}
