package com.doubleclick.marktinhome

import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.ScreenModelStore
import kotlin.random.Random

/**
 * Creates screen models the way Voyager does on a screen, each under its own holder key, so each
 * gets its own coroutine scope, and [disposeAll] cancels them like leaving the screen would.
 * (A model created with a plain constructor would share Voyager's "standalone" scope.)
 */
@OptIn(InternalVoyagerApi::class)
class TestScreenModels {
    val holders = mutableListOf<String>()

    inline fun <reified T : ScreenModel> create(noinline factory: () -> T): T {
        val holder = "test-holder-${Random.nextLong()}"
        holders += holder
        return ScreenModelStore.getOrPut(holder, null, factory)
    }

    fun disposeAll() {
        holders.forEach { ScreenModelStore.onDisposeNavigator(it) }
        holders.clear()
    }
}
