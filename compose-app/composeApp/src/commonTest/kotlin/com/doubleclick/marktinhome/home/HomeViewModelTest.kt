package com.doubleclick.marktinhome.home

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.home.HomeEvent
import com.doubleclick.marktinhome.ui.user.screens.home.HomeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun open(): HomeViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return models.create { HomeViewModel(CatalogUseCase(repo)) }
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
        vm.onEvent(HomeEvent.Refresh)

        assertEquals(2, repo.homeCalls)
        assertTrue(vm.state.value.home != null)
        assertFalse(vm.state.value.isRefreshing)
    }
}
