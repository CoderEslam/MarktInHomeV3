package com.doubleclick.marktinhome.orders

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.checkout.FakeOrderRepo
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderAction
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderUpdates
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersEvent
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersState
import com.doubleclick.marktinhome.ui.user.screens.orders.incoming.IncomingOrdersViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class IncomingOrdersViewModelTest {

    private val repo = FakeOrderRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): IncomingOrdersViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return start()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.openStandard(): IncomingOrdersViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return start()
    }

    private fun TestScope.start(): IncomingOrdersViewModel {
        val vm = models.create { IncomingOrdersViewModel(OrderUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    private fun requests(vararg r: Pair<OrderStatus?, Int>): List<Pair<OrderStatus?, Int>> = r.toList()

    private fun order(id: Long, status: OrderStatus) = Order(id = id, status = status.apiValue)

    private fun paged(vararg orders: Order, lastPage: Int = 1) = RequestState.Success(
        ApiPagedResponse(data = orders.toList(), meta = PageMeta(1, 20, orders.size, lastPage))
    )

    /** The backend's list: the orders of [all] whose status matches the filter (null = all). */
    private fun serve(all: List<Order>) {
        repo.incomingResult = { status, _ ->
            paged(*all.filter { status == null || it.status == status.apiValue }.toTypedArray())
        }
    }

    @Test
    fun startsOnThePendingFilterAndInTheLoadingState() = runTest {
        assertTrue(IncomingOrdersState().isLoading)
        serve(listOf(order(1, OrderStatus.PENDING), order(2, OrderStatus.ACCEPTED)))
        val vm = open()
        assertEquals(OrderStatus.PENDING, vm.state.value.status)
        assertEquals(requests(OrderStatus.PENDING to 1), repo.incomingRequests)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
    }

    @Test
    fun selectingAChipReloadsPageOneWithThatStatusAndAllSendsNone() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING), order(2, OrderStatus.ACCEPTED), order(3, OrderStatus.CANCELLED)))
        val vm = open()
        vm.onEvent(IncomingOrdersEvent.SelectStatus(OrderStatus.ACCEPTED))
        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
        vm.onEvent(IncomingOrdersEvent.SelectStatus(null))
        assertEquals(3, vm.state.value.items.size)
        assertEquals(
            listOf(OrderStatus.PENDING to 1, OrderStatus.ACCEPTED to 1, null to 1),
            repo.incomingRequests
        )
        // The same chip again asks for nothing.
        vm.onEvent(IncomingOrdersEvent.SelectStatus(null))
        assertEquals(3, repo.incomingRequests.size)
    }

    @Test
    fun acceptReplacesOrderInListUnderAll() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING), order(2, OrderStatus.PENDING)))
        val vm = open()
        vm.onEvent(IncomingOrdersEvent.SelectStatus(null))
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))

        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        assertEquals(1L, vm.state.value.pendingDecision?.orderId)
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)

        assertEquals(listOf(1L), repo.accepted)
        assertEquals(listOf(1L, 2L), vm.state.value.items.map { it.id })
        assertEquals(listOf("ACCEPTED", "PENDING"), vm.state.value.items.map { it.status })
        assertNull(vm.state.value.pendingDecision)
        assertEquals(2, vm.state.value.total)
    }

    @Test
    fun acceptRemovesTheOrderUnderPending() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING), order(2, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))

        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)

        assertEquals(listOf(2L), vm.state.value.items.map { it.id })
        assertEquals(1, vm.state.value.total)
    }

    @Test
    fun removingARowFromAnUnfinishedPendingListReloadsSoNoOrderIsSkipped() = runTest {
        repo.incomingResult = { _, p ->
            RequestState.Success(
                ApiPagedResponse(
                    data = (if (p == 1) 1..20 else 21..25).map { order(it.toLong(), OrderStatus.PENDING) },
                    meta = PageMeta(p, 20, 25, 2)
                )
            )
        }
        val vm = open()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertEquals(requests(OrderStatus.PENDING to 1, OrderStatus.PENDING to 1), repo.incomingRequests)
    }

    @Test
    fun removingTheLastRowOfTheLastPageNeedsNoReload() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertEquals(1, repo.incomingRequests.size)
    }

    @Test
    fun cancelCallsTheCancelEndpoint() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.CANCELLED)))
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.CANCEL))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertEquals(listOf(1L), repo.cancelled)
        assertTrue(repo.accepted.isEmpty())
        assertTrue(vm.state.value.items.isEmpty())
    }

    @Test
    fun dismissingTheDialogSendsNothing() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.DismissDecision)
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertNull(vm.state.value.pendingDecision)
        assertTrue(repo.accepted.isEmpty())
    }

    @Test
    fun conflictReloadsList() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Error(
            ServerMessage.wrap("This order was already handled."), StatusCode.Conflict
        )
        // Meanwhile the other device accepted it.
        serve(listOf(order(1, OrderStatus.ACCEPTED)))

        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)

        assertEquals("This order was already handled.", ServerMessage.unwrap(vm.state.value.message))
        assertEquals(requests(OrderStatus.PENDING to 1, OrderStatus.PENDING to 1), repo.incomingRequests)
        assertTrue(vm.state.value.items.isEmpty())
        assertFalse(vm.state.value.isDeciding)
    }

    @Test
    fun aNotFoundAnswerShowsTheServerTextAndKeepsTheList() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Error(ServerMessage.wrap("Order not found."), StatusCode.NotFound)
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertEquals("Order not found.", ServerMessage.unwrap(vm.state.value.message))
        assertEquals(1, repo.incomingRequests.size)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun aRawErrorBodyBecomesTheGenericKey() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = open()
        repo.decisionResult = RequestState.Error("<html>502</html>")
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun confirmingTwiceWhileTheRequestRunsSendsOne() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING)))
        val vm = openStandard()
        runCurrent()
        repo.decisionGate = CompletableDeferred()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))

        // Both taps arrive before the dispatcher runs the first launch: only the flag set
        // before `launch` can stop the second one.
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        runCurrent()
        assertEquals(listOf(1L), repo.accepted)
        assertTrue(vm.state.value.isDeciding)

        repo.decisionGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L), repo.accepted)
        assertFalse(vm.state.value.isDeciding)
        assertTrue(vm.state.value.items.isEmpty())
    }

    @Test
    fun anotherRowCannotBeDecidedWhileOneIsRunning() = runTest {
        serve(listOf(order(1, OrderStatus.PENDING), order(2, OrderStatus.PENDING)))
        val vm = openStandard()
        runCurrent()
        repo.decisionGate = CompletableDeferred()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = order(1, OrderStatus.ACCEPTED)))
        vm.onEvent(IncomingOrdersEvent.Decide(1, OrderAction.ACCEPT))
        vm.onEvent(IncomingOrdersEvent.ConfirmDecision)
        vm.onEvent(IncomingOrdersEvent.Decide(2, OrderAction.CANCEL))
        runCurrent()
        assertEquals(1L, vm.state.value.pendingDecision?.orderId)
        repo.decisionGate!!.complete(Unit)
        runCurrent()
        assertTrue(repo.cancelled.isEmpty())
    }

    @Test
    fun pagesUntilLastPage() = runTest {
        repo.incomingResult = { _, p ->
            RequestState.Success(
                ApiPagedResponse(
                    data = (if (p == 1) 1..20 else 21..25).map { order(it.toLong(), OrderStatus.PENDING) },
                    meta = PageMeta(p, 20, 25, 2)
                )
            )
        }
        val vm = open()
        vm.onEvent(IncomingOrdersEvent.LoadMore)
        vm.onEvent(IncomingOrdersEvent.LoadMore)
        assertEquals(25, vm.state.value.items.size)
        assertEquals(requests(OrderStatus.PENDING to 1, OrderStatus.PENDING to 2), repo.incomingRequests)
    }

    @Test
    fun aFailedFirstPageShowsTheErrorAndRetryRecovers() = runTest {
        repo.incomingResult = { _, _ -> RequestState.Error("boom") }
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        serve(listOf(order(1, OrderStatus.PENDING)))
        vm.onEvent(IncomingOrdersEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun anOrderPushInTheForegroundReloadsTheList() = runTest {
        serve(listOf(Order(id = 1, status = "PENDING")))
        val vm = open()
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })

        serve(listOf(Order(id = 2, status = "PENDING"), Order(id = 1, status = "PENDING")))
        OrderUpdates.pushed()
        assertEquals(listOf(2L, 1L), vm.state.value.items.map { it.id })
    }
}
