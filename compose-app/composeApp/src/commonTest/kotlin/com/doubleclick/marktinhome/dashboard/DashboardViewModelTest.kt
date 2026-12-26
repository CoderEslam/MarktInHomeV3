package com.doubleclick.marktinhome.dashboard

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.domain.model.dashboard.MonthStat
import com.doubleclick.domain.model.dashboard.OrderLocation
import com.doubleclick.domain.usecase.DashboardUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardEvent
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardMetric
import com.doubleclick.marktinhome.ui.user.screens.dashboard.DashboardViewModel
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.boundsZoomCap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val repo = FakeDashboardRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun TestScope.viewModel(): DashboardViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { DashboardViewModel(DashboardUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun loadsCurrentYearWithDeviceTz() = runTest {
        val vm = viewModel()

        val call = repo.calls.single()
        assertNull(call.year)
        assertNull(call.month)
        val device = TimeZone.currentSystemDefault().id
        assertEquals(if (device.contains('/')) device else "UTC", call.tz)
        val state = vm.state.value
        assertFalse(state.isLoading)
        assertEquals(2026, state.dashboard?.year)
        assertEquals(12, state.selectedMonth)
        assertEquals(2026, state.selectedYear)
    }

    @Test
    fun changingMonthReloadsAndIgnoresLateOldAnswer() = runTest {
        val vm = viewModel()
        val late = CompletableDeferred<Unit>()
        repo.gates[3] = late

        vm.onEvent(DashboardEvent.SelectMonth(3))
        runCurrent()
        assertTrue(vm.state.value.isRefreshing)
        // The old data stays while the new month loads.
        assertNotNull(vm.state.value.dashboard)

        vm.onEvent(DashboardEvent.SelectMonth(4))
        runCurrent()
        assertEquals(4, vm.state.value.selectedMonth)
        assertFalse(vm.state.value.isRefreshing)

        late.complete(Unit)
        runCurrent()
        assertEquals(4, vm.state.value.selectedMonth)
        assertEquals(listOf<Int?>(null, 3, 4), repo.calls.map { it.month })
        assertEquals(2026, repo.calls.last().year)
    }

    @Test
    fun changingYearReloadsThatYear() = runTest {
        val vm = viewModel()

        vm.onEvent(DashboardEvent.SelectYear(2025))
        runCurrent()

        assertEquals(2025, repo.calls.last().year)
        assertEquals(2025, vm.state.value.selectedYear)
    }

    @Test
    fun aMonthPickedBeforeTheYearAnswersKeepsThatYear() = runTest {
        val vm = viewModel()
        val held = CompletableDeferred<Unit>()
        repo.gates[12] = held

        vm.onEvent(DashboardEvent.SelectYear(2025))
        runCurrent()
        // 2025 has not answered yet: the month picked now is a month of 2025.
        vm.onEvent(DashboardEvent.SelectMonth(3))
        runCurrent()

        assertEquals(FakeDashboardRepo.Call(2025, 3, repo.calls.last().tz), repo.calls.last())
        assertEquals(2025, vm.state.value.selectedYear)
        assertEquals(3, vm.state.value.selectedMonth)
        held.complete(Unit)
        runCurrent()
        assertEquals(2025, vm.state.value.selectedYear)
        assertEquals(3, vm.state.value.selectedMonth)
    }

    @Test
    fun aFailedMonthCanBePickedAgain() = runTest {
        val vm = viewModel()
        repo.answer = { _, _ -> RequestState.Error("boom") }
        vm.onEvent(DashboardEvent.SelectMonth(2))
        runCurrent()
        repo.answer = { y, m -> RequestState.Success(ApiBaseResponse(data = Dashboard(year = y ?: 2026, month = m ?: 12))) }
        vm.onEvent(DashboardEvent.SelectMonth(2))
        runCurrent()
        assertEquals(listOf<Int?>(null, 2, 2), repo.calls.map { it.month })
        assertEquals(2, vm.state.value.selectedMonth)
    }

    @Test
    fun errorThenRetry() = runTest {
        repo.answer = { _, _ -> RequestState.Error("boom") }
        val vm = viewModel()
        assertTrue(vm.state.value.error.isNotEmpty())
        assertNull(vm.state.value.dashboard)
        assertFalse(vm.state.value.isLoading)

        repo.answer = { y, m -> RequestState.Success(ApiBaseResponse(data = Dashboard(year = y ?: 2026, month = m ?: 12))) }
        vm.onEvent(DashboardEvent.Retry)
        runCurrent()

        assertEquals("", vm.state.value.error)
        assertNotNull(vm.state.value.dashboard)
        assertEquals(2, repo.calls.size)
    }

    @Test
    fun laterErrorKeepsDataAndShowsMessage() = runTest {
        val vm = viewModel()
        repo.answer = { _, _ -> RequestState.Error("boom") }

        vm.onEvent(DashboardEvent.SelectMonth(2))
        runCurrent()

        assertNotNull(vm.state.value.dashboard)
        assertEquals("", vm.state.value.error)
        assertTrue(vm.state.value.message.isNotEmpty())
        // The month that failed to load is not the selected one.
        assertEquals(12, vm.state.value.selectedMonth)
    }

    @Test
    fun emptyDashboardShowsZeros() = runTest {
        repo.answer = { _, _ -> RequestState.Success(ApiBaseResponse(data = Dashboard())) }
        val vm = viewModel()

        val state = vm.state.value
        assertNotNull(state.dashboard)
        assertEquals(12, state.monthValues.size)
        assertTrue(state.monthValues.all { it == 0f })
        assertTrue(state.dayValues.isEmpty())
        assertEquals(0.0, state.dashboard?.totalSales)
        assertEquals("", state.error)
    }

    @Test
    fun toggleSwitchesOrdersAndSales() = runTest {
        repo.answer = { y, m ->
            RequestState.Success(
                ApiBaseResponse(
                    data = Dashboard(year = y ?: 2026, month = m ?: 12, months = listOf(MonthStat(1, orders = 3, sales = 40.5)))
                )
            )
        }
        val vm = viewModel()
        assertEquals(DashboardMetric.Orders, vm.state.value.metric)
        assertEquals(3f, vm.state.value.monthValues[0])

        vm.onEvent(DashboardEvent.SetMetric(DashboardMetric.Sales))
        runCurrent()

        assertEquals(40.5f, vm.state.value.monthValues[0])
        // Switching the chart is not a reload.
        assertEquals(1, repo.calls.size)
    }

    @Test
    fun samePointCapsZoom() {
        val here = OrderLocation(orderId = 1, latitude = 30.05, longitude = 31.23)
        // Several orders at one address: the box has no size, so the camera must not zoom all the way in.
        assertEquals(15f, boundsZoomCap(listOf(here, here.copy(orderId = 2), here.copy(orderId = 3))))
        assertEquals(15f, boundsZoomCap(listOf(here)))
        // Different places fit as they are; nothing to fit means no cap.
        assertNull(boundsZoomCap(listOf(here, here.copy(orderId = 2, longitude = 31.24))))
        assertNull(boundsZoomCap(emptyList()))
    }
}
