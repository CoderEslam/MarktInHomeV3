package com.doubleclick.marktinhome.orders

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.model.order.orderStatus
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.checkout.FakeOrderRepo
import com.doubleclick.marktinhome.ui.user.screens.orders.OrderAction
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsEvent
import com.doubleclick.marktinhome.ui.user.screens.orders.details.OrderDetailsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class OrderDetailsViewModelTest {

    private val repo = FakeOrderRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(order: Order, asSeller: Boolean): OrderDetailsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { OrderDetailsViewModel(OrderUseCase(repo), order, asSeller) }
    }

    @Test
    fun aBuyerCannotDecide() = runTest {
        val vm = open(Order(id = 1, status = "PENDING"), asSeller = false)
        vm.onEvent(OrderDetailsEvent.Decide(OrderAction.ACCEPT))
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        runCurrent()
        assertTrue(repo.accepted.isEmpty())
        assertFalse(vm.state.value.canDecide)
    }

    @Test
    fun anUnknownStatusIsNeverDecidableAndKeepsItsRawText() = runTest {
        val vm = open(Order(id = 3, status = "SHIPPED"), asSeller = true)
        assertFalse(vm.state.value.canDecide)
        assertEquals(OrderStatus.UNKNOWN, vm.state.value.order.orderStatus)
        assertEquals("SHIPPED", vm.state.value.order.status)
        vm.onEvent(OrderDetailsEvent.Decide(OrderAction.ACCEPT))
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        runCurrent()
        assertTrue(repo.accepted.isEmpty())
    }

    @Test
    fun aSellerOnlyDecidesPendingOrders() = runTest {
        assertFalse(open(Order(id = 1, status = "ACCEPTED"), asSeller = true).state.value.canDecide)
        assertTrue(open(Order(id = 2, status = "PENDING"), asSeller = true).state.value.canDecide)
    }

    @Test
    fun acceptingShowsTheNewStatusAfterTheDialog() = runTest {
        val vm = open(Order(id = 1, status = "PENDING"), asSeller = true)
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = Order(id = 1, status = "ACCEPTED")))
        vm.onEvent(OrderDetailsEvent.Decide(OrderAction.ACCEPT))
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        runCurrent()
        assertEquals("ACCEPTED", vm.state.value.order.status)
        assertFalse(vm.state.value.canDecide)
    }

    @Test
    fun confirmingTwiceSendsOneRequest() = runTest {
        val vm = open(Order(id = 1, status = "PENDING"), asSeller = true)
        repo.decisionGate = CompletableDeferred()
        repo.decisionResult = RequestState.Success(ApiBaseResponse(data = Order(id = 1, status = "CANCELLED")))
        vm.onEvent(OrderDetailsEvent.Decide(OrderAction.CANCEL))
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        runCurrent()
        assertEquals(listOf(1L), repo.cancelled)
        repo.decisionGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L), repo.cancelled)
    }

    @Test
    fun aConflictShowsTheServerTextAndHidesTheButtons() = runTest {
        val vm = open(Order(id = 1, status = "PENDING"), asSeller = true)
        repo.decisionResult = RequestState.Error(ServerMessage.wrap("This order was already handled."), StatusCode.Conflict)
        vm.onEvent(OrderDetailsEvent.Decide(OrderAction.ACCEPT))
        vm.onEvent(OrderDetailsEvent.ConfirmDecision)
        runCurrent()
        assertEquals("This order was already handled.", ServerMessage.unwrap(vm.state.value.message))
        assertFalse(vm.state.value.canDecide)
    }
}
