package com.doubleclick.marktinhome.orders

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.checkout.FakeOrderRepo
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersEvent
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersState
import com.doubleclick.marktinhome.ui.user.screens.orders.MyOrdersViewModel
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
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
class MyOrdersViewModelTest {

    private val repo = FakeOrderRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): MyOrdersViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { MyOrdersViewModel(OrderUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun page(ids: IntRange, page: Int, lastPage: Int, total: Int) = RequestState.Success(
        ApiPagedResponse(
            data = ids.map { Order(id = it.toLong()) },
            meta = PageMeta(currentPage = page, perPage = 20, total = total, lastPage = lastPage)
        )
    )

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(MyOrdersState().isLoading)
        assertTrue(MyOrdersState().showSkeleton)
    }

    @Test
    fun pagesUntilLastPage() = runTest {
        repo.myOrdersResult = { p ->
            if (p == 1) page(1..20, 1, 2, 25) else page(21..25, 2, 2, 25)
        }
        val vm = open()
        assertEquals(20, vm.state.value.items.size)
        assertTrue(vm.state.value.hasMore)

        vm.onEvent(MyOrdersEvent.LoadMore)
        assertEquals((1L..25L).toList(), vm.state.value.items.map { it.id })
        assertFalse(vm.state.value.hasMore)

        // At the last page nothing more is asked.
        vm.onEvent(MyOrdersEvent.LoadMore)
        assertEquals(listOf(1, 2), repo.myOrdersRequests)
    }

    @Test
    fun overlappingPagesDoNotRepeatRows() = runTest {
        repo.myOrdersResult = { p -> if (p == 1) page(1..20, 1, 2, 25) else page(16..25, 2, 2, 25) }
        val vm = open()
        vm.onEvent(MyOrdersEvent.LoadMore)
        assertEquals((1L..25L).toList(), vm.state.value.items.map { it.id })
    }

    @Test
    fun aFailedFirstPageShowsTheGenericKeyAndRetryRecovers() = runTest {
        repo.myOrdersResult = { RequestState.Error("boom") }
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        repo.myOrdersResult = { page(1..2, 1, 1, 2) }
        vm.onEvent(MyOrdersEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(2, vm.state.value.items.size)
    }

    @Test
    fun aFailedNextPageKeepsTheRowsAndLoadMoreRetriesIt() = runTest {
        repo.myOrdersResult = { p -> if (p == 1) page(1..20, 1, 2, 25) else RequestState.Error("boom") }
        val vm = open()
        vm.onEvent(MyOrdersEvent.LoadMore)
        assertEquals(20, vm.state.value.items.size)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.loadMoreError)

        repo.myOrdersResult = { p -> if (p == 1) page(1..20, 1, 2, 25) else page(21..25, 2, 2, 25) }
        vm.onEvent(MyOrdersEvent.LoadMore)
        assertEquals(25, vm.state.value.items.size)
        assertEquals("", vm.state.value.loadMoreError)
    }

    @Test
    fun aFailedRefreshKeepsTheRowsAndShowsAMessage() = runTest {
        repo.myOrdersResult = { page(1..3, 1, 1, 3) }
        val vm = open()
        repo.myOrdersResult = { RequestState.Error("boom") }
        vm.onEvent(MyOrdersEvent.Refresh)
        assertEquals(3, vm.state.value.items.size)
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)

        vm.onEvent(MyOrdersEvent.ClearMessage)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aSlowFirstPageIsNotRequestedTwice() = runTest {
        val gate = CompletableDeferred<Unit>()
        repo.myOrdersGate = { gate }
        repo.myOrdersResult = { page(1..2, 1, 1, 2) }
        val vm = open()
        vm.onEvent(MyOrdersEvent.LoadMore)
        vm.onEvent(MyOrdersEvent.LoadMore)
        gate.complete(Unit)
        assertEquals(listOf(1), repo.myOrdersRequests)
        assertEquals(2, vm.state.value.items.size)
    }

    @Test
    fun anOrderPushInTheForegroundReloadsTheList() = runTest {
        repo.myOrdersResult = { page(1..1, 1, 1, 1) }
        val vm = open()
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })

        // The seller decided an order: the push is only a hint, the list reloads from the API.
        repo.myOrdersResult = { page(1..2, 1, 1, 2) }
        OrderUpdates.pushed()
        assertEquals(listOf(1L, 2L), vm.state.value.items.map { it.id })
    }
}
