package com.doubleclick.marktinhome

import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.ScreenModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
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

    /**
     * The end of a test (`@AfterTest`): disposes every model, then resets Main. After `runTest` has
     * returned nobody runs the test's dispatcher any more, so the models' cancellation would never
     * reach their collectors: a collector of a global flow (GroupUpdates, OrderUpdates) would stay
     * subscribed for the rest of the run. An unconfined Main runs that cancellation in place.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun tearDown() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        disposeAll()
        Dispatchers.resetMain()
    }
}
