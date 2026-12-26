package com.doubleclick.marktinhome.home

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.home.HomeEvent
import com.doubleclick.marktinhome.ui.user.screens.home.HomeViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    /** A screen left listening by an earlier test would make AdminCatalogUpdates drop events. */
    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, AdminCatalogUpdates.subscriptionCount.value, "an AdminCatalogUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun open(): HomeViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return models.create { HomeViewModel(CatalogUseCase(repo)) }
    }

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(com.doubleclick.marktinhome.ui.user.screens.home.HomeState().isLoading)
    }

    @Test
    fun loadsHomeOnStart() = runTest {
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals(1, repo.homeCalls)
        assertEquals(Home.Sample, vm.state.value.home)
        assertFalse(vm.state.value.isLoading)
        assertEquals("", vm.state.value.error)
    }

    @Test
    fun homeReloadsAfterAdminChange() = runTest {
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals(1, repo.homeCalls)

        val fresh = Home(trademarks = listOf(Trademark(1, "Acme")))
        repo.homeResult = RequestState.Success(ApiBaseResponse(data = fresh))
        AdminCatalogUpdates.changed()

        assertEquals(2, repo.homeCalls)
        assertEquals(fresh, vm.state.value.home)
    }

    @Test
    fun homeShowsErrorAndRetries() = runTest {
        repo.homeResult = RequestState.Error("Network error: timeout")
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.home)

        val loaded = Home(trademarks = listOf(Trademark(1, "Acme")))
        repo.homeResult = RequestState.Success(ApiBaseResponse(data = loaded))
        vm.onEvent(HomeEvent.Retry)

        assertEquals(2, repo.homeCalls)
        assertEquals("", vm.state.value.error)
        assertEquals(loaded, vm.state.value.home)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun serverTextIsKeptMarkedForTheScreen() = runTest {
        repo.homeResult = RequestState.Error(ServerMessage.wrap("Maintenance"))
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals("Maintenance", ServerMessage.unwrap(vm.state.value.error))
    }

    @Test
    fun refreshKeepsTheOldHomeUntilTheNewOneArrives() = runTest {
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val old = vm.state.value.home
        val gate = CompletableDeferred<Unit>()
        repo.homeGate = gate

        vm.onEvent(HomeEvent.Refresh)

        // The request is still waiting: the old home is on screen under the spinner.
        assertTrue(vm.state.value.isRefreshing)
        assertFalse(vm.state.value.isLoading)
        assertEquals(old, vm.state.value.home)
        assertNotNull(vm.state.value.home)

        val fresh = Home(trademarks = listOf(Trademark(1, "Acme")))
        repo.homeResult = RequestState.Success(ApiBaseResponse(data = fresh))
        gate.complete(Unit)

        assertFalse(vm.state.value.isRefreshing)
        assertEquals(fresh, vm.state.value.home)
    }

    @Test
    fun failedRefreshKeepsTheContentAndShowsAMessage() = runTest {
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val old = vm.state.value.home
        repo.homeResult = RequestState.Error("Network error: timeout")

        vm.onEvent(HomeEvent.Refresh)

        assertEquals(old, vm.state.value.home)
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isRefreshing)

        vm.onEvent(HomeEvent.Message(""))
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aRequestInFlightBlocksRetryAndRefresh() = runTest {
        val gate = CompletableDeferred<Unit>()
        repo.homeGate = gate
        val vm = open()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals(1, repo.homeCalls)
        assertTrue(vm.state.value.isLoading)

        vm.onEvent(HomeEvent.Retry)
        vm.onEvent(HomeEvent.Refresh)
        assertEquals(1, repo.homeCalls)

        gate.complete(Unit)
        assertEquals(1, repo.homeCalls)
        assertFalse(vm.state.value.isLoading)

        // Once it has answered, a new request is allowed again.
        vm.onEvent(HomeEvent.Refresh)
        assertEquals(2, repo.homeCalls)
    }
}
