package com.doubleclick.marktinhome.product

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesEvent
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesState
import com.doubleclick.marktinhome.ui.user.screens.favorites.FavoritesViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FavoritesViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): FavoritesViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { FavoritesViewModel(CatalogUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun favorites(vararg ids: Long) =
        RequestState.Success(ApiBaseResponse(data = ids.map { ProductSummary(id = it, name = "P$it") }))

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(FavoritesState().isLoading)
    }

    @Test
    fun loadsTheFavoritesOnStart() = runTest {
        repo.favoritesResult = favorites(1, 2)
        val vm = open()
        assertEquals(listOf(1L, 2L), vm.state.value.items.map { it.id })
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun anErrorShowsTheGenericKeyAndRetryRecovers() = runTest {
        repo.favoritesResult = RequestState.Error("boom")
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        repo.favoritesResult = favorites(5)
        vm.onEvent(FavoritesEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun aFailedRefreshKeepsTheRowsAndShowsAMessage() = runTest {
        repo.favoritesResult = favorites(1)
        val vm = open()
        repo.favoritesResult = RequestState.Error("boom")
        vm.onEvent(FavoritesEvent.Refresh)
        assertEquals(1, vm.state.value.items.size)
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun removingAFavoriteDropsItAtOnceAndRestoresItOnFailure() = runTest {
        repo.favoritesResult = favorites(1, 2)
        val vm = open()
        vm.onEvent(FavoritesEvent.Remove(1))
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
        assertEquals(listOf("remove:1"), repo.favoriteCalls)

        repo.removeFavoriteResult = RequestState.Error("boom")
        vm.onEvent(FavoritesEvent.Remove(2))
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun resumeOnTheFirstAppearanceDoesNotLoadAgain() = runTest {
        repo.favoritesResult = favorites(1)
        val vm = open()
        // The screen sends Resume on every appearance, the first included.
        // (open() already loaded once; before that a Resume must not start a second load.)
        assertEquals(1, repo.favoritesCalls)
        val fresh = models.create { FavoritesViewModel(CatalogUseCase(repo)) }
        fresh.onEvent(FavoritesEvent.Resume)
        assertEquals(1, repo.favoritesCalls)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun resumeAfterReturningReloadsQuietlyWithoutTheSkeleton() = runTest {
        repo.favoritesResult = favorites(1, 2)
        val vm = open()
        // Unfavorited on the product page meanwhile.
        repo.favoritesResult = favorites(2)
        val gate = CompletableDeferred<Unit>()
        repo.favoritesGate = gate
        vm.onEvent(FavoritesEvent.Resume)

        // Rows stay, no skeleton and no spinner, while the request runs.
        assertEquals(listOf(1L, 2L), vm.state.value.items.map { it.id })
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshing)

        gate.complete(Unit)
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
    }

    @Test
    fun aQuietReloadThatFailsShowsNothing() = runTest {
        repo.favoritesResult = favorites(1)
        val vm = open()
        repo.favoritesResult = RequestState.Error("boom")
        vm.onEvent(FavoritesEvent.Resume)
        assertEquals(1, vm.state.value.items.size)
        assertEquals("", vm.state.value.message)
        assertEquals("", vm.state.value.error)
    }

    @Test
    fun aRefreshAnsweredAfterARemoveDoesNotBringTheItemBack() = runTest {
        repo.favoritesResult = favorites(1, 2)
        val vm = open()
        val gate = CompletableDeferred<Unit>()
        repo.favoritesGate = gate
        vm.onEvent(FavoritesEvent.Resume) // snapshot still holds 1 and 2
        vm.onEvent(FavoritesEvent.Remove(1))
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })

        gate.complete(Unit)
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
    }
}
